package cool.drinkup.drinkup.webpayment.internal.controller;

import cool.drinkup.drinkup.shared.spi.CommonResp;
import cool.drinkup.drinkup.user.spi.MembershipDTO;
import cool.drinkup.drinkup.webpayment.internal.controller.req.GrantWebPaymentRequest;
import cool.drinkup.drinkup.webpayment.internal.service.WebPaymentService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/internal/web-payments")
@RequiredArgsConstructor
public class WebPaymentInternalController {
    private final WebPaymentService webPaymentService;

    @Value("${drinkup.web-payment.internal-secret:}")
    private String internalSecret;

    @PostMapping("/grant")
    public ResponseEntity<CommonResp<MembershipDTO>> grant(
            @RequestHeader(value = "X-Internal-Secret", required = false) String providedSecret,
            @Valid @RequestBody GrantWebPaymentRequest request) {
        if (!secretMatches(providedSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(CommonResp.error("Unauthorized"));
        }
        return ResponseEntity.ok(CommonResp.success(webPaymentService.grant(request)));
    }

    private boolean secretMatches(String providedSecret) {
        if (!StringUtils.hasText(internalSecret) || !StringUtils.hasText(providedSecret)) return false;
        return MessageDigest.isEqual(
                internalSecret.getBytes(StandardCharsets.UTF_8),
                providedSecret.getBytes(StandardCharsets.UTF_8));
    }
}
