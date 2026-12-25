package com.example.ebankservice.controllers;

import com.example.ebankservice.entities.BankAccount;
import com.example.ebankservice.serivces.BankAccountService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class BankAccountController {
    private BankAccountService bankAccountService ;

    public BankAccountController(BankAccountService bankAccountService) {
        this.bankAccountService = bankAccountService;
    }
    @GetMapping("/bankAccounts")
    public List<BankAccount> bankAccountList(@AuthenticationPrincipal Jwt jwt){
        advisor(jwt);
        return bankAccountService.bankAccountList();
    }
    @GetMapping("/bankAccounts/{id}")
    public BankAccount findBankAccountById(@PathVariable String id,@AuthenticationPrincipal Jwt jwt){
        advisor(jwt);
        return bankAccountService.findBankAccountById(id);
    }
    @PostMapping("/bankAccounts")
    public BankAccount saveBankAccount (@RequestBody BankAccount bankAccount){
        throw new ResponseStatusException(HttpStatus.GONE,"Direct account creation is disabled; use account opening requests");
    }
    private void advisor(Jwt jwt){if(jwt==null||java.util.Collections.disjoint(com.example.ebankservice.opening.OpeningController.roles(jwt),java.util.Set.of("CONSEILLER","ADMIN")))throw new ResponseStatusException(HttpStatus.FORBIDDEN);}
}
