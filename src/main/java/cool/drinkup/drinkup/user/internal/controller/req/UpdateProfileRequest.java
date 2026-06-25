package cool.drinkup.drinkup.user.internal.controller.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "更新个人资料请求")
public class UpdateProfileRequest {

    @Size(min = 2, max = 24, message = "昵称长度需在2-24个字符之间")
    @Schema(description = "用户昵称")
    private String nickname;

    @Size(max = 512, message = "头像地址长度不能超过512个字符")
    @Schema(description = "用户头像地址或内置头像标识")
    private String avatar;
}
