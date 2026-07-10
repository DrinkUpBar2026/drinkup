package cool.drinkup.drinkup.webpayment.internal.controller.req;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GrantWebPaymentRequest {
    @NotNull private Long userId;
    @NotBlank private String provider;
    @NotBlank private String providerPaymentId;
    @NotBlank private String plan;
    private Long amountTotal;
    private String currency;
}
