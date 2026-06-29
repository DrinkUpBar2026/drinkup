package cool.drinkup.drinkup.workflow.internal.controller.workflow.resp;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 库存识别免费额度状态：供前端展示「PRO ×N」与拦截判断。 */
@Data
@AllArgsConstructor
public class WorkflowStockQuotaResp {
    /** 是否会员（会员无限识别） */
    private boolean pro;
    /** 免费总额度上限 */
    private int limit;
    /** 已累计使用次数 */
    private int used;
    /** 剩余免费次数（会员视为无限，返回 limit 占位） */
    private int remaining;
}
