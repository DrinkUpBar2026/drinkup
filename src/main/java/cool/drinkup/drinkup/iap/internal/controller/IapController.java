package cool.drinkup.drinkup.iap.internal.controller;

import cool.drinkup.drinkup.iap.internal.controller.req.VerifyReceiptRequest;
import cool.drinkup.drinkup.iap.internal.service.IapException;
import cool.drinkup.drinkup.iap.internal.service.IapService;
import cool.drinkup.drinkup.shared.spi.CommonResp;
import cool.drinkup.drinkup.user.spi.AuthenticatedUserDTO;
import cool.drinkup.drinkup.user.spi.AuthenticationServiceFacade;
import cool.drinkup.drinkup.user.spi.MembershipDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/iap")
@RequiredArgsConstructor
@Tag(name = "内购", description = "Apple 内购验票与会员开通")
public class IapController {

    private final IapService iapService;
    private final AuthenticationServiceFacade authenticationServiceFacade;

    @Operation(summary = "校验收据并开通会员", description = "客户端购买成功后上送收据，服务端验票后开通/顺延会员")
    @PostMapping("/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CommonResp<MembershipDTO>> verify(@Valid @RequestBody VerifyReceiptRequest request) {
        AuthenticatedUserDTO currentUser = authenticationServiceFacade
                .getCurrentAuthenticatedUser()
                .orElse(null);
        if (currentUser == null) {
            return ResponseEntity.ok(CommonResp.error("未登录"));
        }
        try {
            MembershipDTO membership =
                    iapService.verifyAndGrant(currentUser.userId(), request.getReceipt(), request.getTransactionId());
            return ResponseEntity.ok(CommonResp.success(membership));
        } catch (IapException e) {
            log.warn("验票失败: userId={} msg={}", currentUser.userId(), e.getMessage());
            return ResponseEntity.ok(CommonResp.error(e.getMessage()));
        } catch (Exception e) {
            log.error("验票异常: userId={}", currentUser.userId(), e);
            return ResponseEntity.ok(CommonResp.error("验票服务异常，请稍后重试"));
        }
    }
}
