package com.paywave.wallet.service;

import com.paywave.common.events.PaymentCompletedEvent;
import com.paywave.common.events.PaymentFailedEvent;
import com.paywave.common.events.PaymentInitiatedEvent;
import com.paywave.common.events.Topics;
import com.paywave.common.events.UserRegisteredEvent;
import com.paywave.wallet.dto.TransactionResponse;
import com.paywave.wallet.dto.WalletResponse;
import com.paywave.wallet.entity.ProcessedEvent;
import com.paywave.wallet.entity.TransactionType;
import com.paywave.wallet.entity.Wallet;
import com.paywave.wallet.entity.WalletTransaction;
import com.paywave.wallet.exception.NotFoundException;
import com.paywave.wallet.messaging.OutboundEvent;
import com.paywave.wallet.repository.ProcessedEventRepository;
import com.paywave.wallet.repository.WalletRepository;
import com.paywave.wallet.repository.WalletTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class WalletService {

    private static final Logger log = LoggerFactory.getLogger(WalletService.class);

    private final WalletRepository wallets;
    private final WalletTransactionRepository transactions;
    private final ProcessedEventRepository processedEvents;
    private final ApplicationEventPublisher events;
    private final BigDecimal welcomeBonus;

    public WalletService(WalletRepository wallets, WalletTransactionRepository transactions,
                         ProcessedEventRepository processedEvents, ApplicationEventPublisher events,
                         @Value("${wallet.welcome-bonus:0}") BigDecimal welcomeBonus) {
        this.wallets = wallets;
        this.transactions = transactions;
        this.processedEvents = processedEvents;
        this.events = events;
        this.welcomeBonus = welcomeBonus;
    }

    /** Reaction to user.registered: open a wallet with the welcome bonus. */
    @Transactional
    public void openWallet(UserRegisteredEvent event) {
        if (alreadyProcessed(event.eventId()) || wallets.existsByUserId(event.userId())) {
            return;
        }
        Wallet wallet = wallets.save(new Wallet(event.userId(), welcomeBonus));
        if (welcomeBonus.signum() > 0) {
            transactions.save(new WalletTransaction(wallet.getId(), TransactionType.CREDIT, welcomeBonus,
                    wallet.getBalance(), null, "Welcome bonus"));
        }
        log.info("Opened wallet {} for user {} with balance {}", wallet.getId(), event.userId(), wallet.getBalance());
    }

    /**
     * Reaction to payment.initiated: step 2 of the saga.
     * Debit and ledger row and processed-event marker are one DB transaction; the result event is
     * published only after that commits.
     */
    @Transactional
    public void processPayment(PaymentInitiatedEvent event) {
        if (alreadyProcessed(event.eventId())) {
            log.info("Event {} already processed, skipping duplicate", event.eventId());
            return;
        }

        Wallet wallet = wallets.findByUserId(event.userId()).orElse(null);
        if (wallet == null) {
            publishFailed(event, "Wallet not found");
            return;
        }
        if (!wallet.canPay(event.amount())) {
            publishFailed(event, "Insufficient balance: available " + wallet.getBalance() + " " + wallet.getCurrency());
            return;
        }

        wallet.debit(event.amount());
        transactions.save(new WalletTransaction(wallet.getId(), TransactionType.DEBIT, event.amount(),
                wallet.getBalance(), event.paymentId(), "Bill payment to " + event.billerName()));

        PaymentCompletedEvent completed = new PaymentCompletedEvent(UUID.randomUUID().toString(),
                event.paymentId(), event.userId(), event.billerName(), event.amount(), wallet.getBalance(),
                Instant.now());
        events.publishEvent(new OutboundEvent(Topics.PAYMENT_COMPLETED, String.valueOf(event.userId()), completed));
        log.info("Debited {} from wallet {} for payment {}", event.amount(), wallet.getId(), event.paymentId());
    }

    @Transactional
    public WalletResponse topUp(Long userId, BigDecimal amount) {
        Wallet wallet = findWallet(userId);
        wallet.credit(amount);
        transactions.save(new WalletTransaction(wallet.getId(), TransactionType.CREDIT, amount,
                wallet.getBalance(), null, "Wallet top-up"));
        return WalletResponse.from(wallet);
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(Long userId) {
        return WalletResponse.from(findWallet(userId));
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactions(Long userId) {
        Wallet wallet = findWallet(userId);
        return transactions.findByWalletIdOrderByCreatedAtDesc(wallet.getId()).stream()
                .map(TransactionResponse::from).toList();
    }

    private Wallet findWallet(Long userId) {
        return wallets.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Wallet not found yet. It opens a moment after sign-up."));
    }

    /** Checks the marker and, if new, saves it in the current transaction. */
    private boolean alreadyProcessed(String eventId) {
        if (processedEvents.existsById(eventId)) {
            return true;
        }
        processedEvents.save(new ProcessedEvent(eventId));
        return false;
    }

    private void publishFailed(PaymentInitiatedEvent event, String reason) {
        PaymentFailedEvent failed = new PaymentFailedEvent(UUID.randomUUID().toString(), event.paymentId(),
                event.userId(), event.billerName(), event.amount(), reason, Instant.now());
        events.publishEvent(new OutboundEvent(Topics.PAYMENT_FAILED, String.valueOf(event.userId()), failed));
        log.info("Payment {} refused: {}", event.paymentId(), reason);
    }
}
