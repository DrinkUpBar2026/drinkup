package cool.drinkup.drinkup.wine.internal.controller.resp;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 后台编辑用的饮品详情:image/cardImage/processedImage 返回**原始 key**(供表单原样回传,
 * 避免被 getImageUrl 二次拼接),另附 *Url 字段供前端预览展示。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminWineVo extends WorkflowWineVo {
    private String imageUrl;
    private String cardImageUrl;
    private String processedImageUrl;
}
