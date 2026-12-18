package com.paywave.wallet.controller;

import com.paywave.common.web.GatewayHeaders;
import com.paywave.wallet.dto.TopUpRequest;
import com.paywave.wallet.dto.TransactionResponse;
import com.paywave.wallet.dto.WalletResponse;
import com.paywave.wallet.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wallets")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/me")
    public WalletResponse myWallet(@RequestHeader(GatewayHeaders.USER_ID) Long userId) {
        return walletService.getWallet(userId);
    }

    @PostMapping("/me/top-up")
    public WalletResponse topUp(@RequestHeader(GatewayHeaders.USER_ID) Long userId,
                                @Valid @RequestBody TopUpRequest request) {
        return walletService.topUp(userId, request.amount());
    }

    @GetMapping("/me/transactions")
    public List<TransactionResponse> myTransactions(@RequestHeader(GatewayHeaders.USER_ID) Long userId) {
        return walletService.getTransactions(userId);
    }
}
