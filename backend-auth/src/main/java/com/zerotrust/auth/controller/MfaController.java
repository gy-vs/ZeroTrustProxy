package com.zerotrust.auth.controller;

import com.zerotrust.auth.dto.MfaLoginRequest;
import com.zerotrust.auth.dto.MfaSetupResponse;
import com.zerotrust.auth.dto.MfaVerifyRequest;
import com.zerotrust.auth.service.MfaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/mfa")
@RequiredArgsConstructor
public class MfaController {

    private final MfaService mfaService;

    @PostMapping("/setup")
    public ResponseEntity<MfaSetupResponse> setup(@RequestParam Long userId, @RequestParam String username) {
        String secret = mfaService.generateSecret();
        String qrCodeUri = mfaService.generateQrCodeUri(secret, username);
        return ResponseEntity.ok(new MfaSetupResponse(secret, qrCodeUri));
    }

    @PostMapping("/verify")
    public ResponseEntity<Boolean> verify(@RequestBody MfaVerifyRequest request) {
        boolean valid = mfaService.verifyCode(request.getSecret(), request.getCode());
        return ResponseEntity.ok(valid);
    }

    @PostMapping("/verify-login")
    public ResponseEntity<Boolean> verifyLogin(@RequestBody MfaLoginRequest request) {
        boolean valid = mfaService.verifyUserMfa(request.getUserId(), request.getCode());
        if (!valid) {
            return ResponseEntity.badRequest().body(false);
        }
        return ResponseEntity.ok(true);
    }

    @PostMapping("/enable")
    public ResponseEntity<Void> enable(@RequestParam Long userId, @RequestParam String secret, @RequestParam String code) {
        if (!mfaService.verifyCode(secret, code)) {
            return ResponseEntity.badRequest().build();
        }
        mfaService.enableMfa(userId, secret);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/disable")
    public ResponseEntity<Void> disable(@RequestParam Long userId, @RequestParam String code) {
        if (!mfaService.verifyUserMfa(userId, code)) {
            return ResponseEntity.badRequest().build();
        }
        mfaService.disableMfa(userId);
        return ResponseEntity.ok().build();
    }
}
