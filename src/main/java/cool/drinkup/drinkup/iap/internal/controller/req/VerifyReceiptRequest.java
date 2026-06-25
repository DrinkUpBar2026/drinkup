package cool.drinkup.drinkup.iap.internal.controller.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "内购验票请求")
public class VerifyReceiptRequest {

    @NotBlank(message = "收据不能为空")
    @Schema(description = "客户端上送的 base64 收据")
    private String receipt;

    @Schema(description = "本次购买的交易号（可空，用于精确定位）")
    private String transactionId;

    @Schema(description = "商品 ID（可空，仅作前端记录）")
    private String productId;
}
