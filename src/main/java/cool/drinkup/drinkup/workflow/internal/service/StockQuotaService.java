package cool.drinkup.drinkup.workflow.internal.service;

import cool.drinkup.drinkup.user.spi.MembershipFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 库存拍照识别的免费额度控制：
 * 非会员每人「累计」有限次数（只统计成功识别），用满后需开通会员；会员不受限。
 * 计数用 Redis，key 不含日期 = 累计总次数（区别于 AI 酒单的「每日」额度）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockQuotaService {

    private final StringRedisTemplate redisTemplate;
    private final MembershipFacade membershipFacade;

    @Value("${drinkup.quota.free-total-stock:5}")
    private int freeTotalLimit;

    private String keyOf(Long userId) {
        return "stock_quota:" + userId;
    }

    public int getLimit() {
        return freeTotalLimit;
    }

    public boolean isMember(Long userId) {
        return userId != null && membershipFacade.getMembership(userId).pro();
    }

    /** 已累计使用次数（会员返回 0，不计数）。 */
    public int getUsed(Long userId) {
        if (userId == null || isMember(userId)) {
            return 0;
        }
        String value = redisTemplate.opsForValue().get(keyOf(userId));
        return value == null ? 0 : Integer.parseInt(value);
    }

    /** 剩余免费次数（会员视为无限，这里返回 limit 作为占位）。 */
    public int getRemaining(Long userId) {
        if (userId == null || isMember(userId)) {
            return freeTotalLimit;
        }
        return Math.max(0, freeTotalLimit - getUsed(userId));
    }

    /**
     * 是否应拦截本次识别（true=拦截，需引导付费）。只读判断，用于流式接口入口。
     * 会员永远放行；非会员累计成功次数达到上限则拦截。
     */
    public boolean isBlocked(Long userId) {
        if (userId == null || isMember(userId)) {
            return false;
        }
        return getUsed(userId) >= freeTotalLimit;
    }

    /**
     * 预占一个免费名额（Redis INCR 原子操作，避免"拍太快并发漏网"的竞态）。
     * 返回 true=占到名额、可继续识别；false=已超额、需引导付费（已把刚占的名额退回）。
     * 会员永远 true 且不计数。key 不设过期 = 累计终身额度。
     */
    public boolean tryAcquire(Long userId) {
        if (userId == null || isMember(userId)) {
            return true;
        }
        Long n = redisTemplate.opsForValue().increment(keyOf(userId));
        if (n == null || n > freeTotalLimit) {
            // 超额：退回刚占的名额，拦截
            redisTemplate.opsForValue().decrement(keyOf(userId));
            log.info("库存识别额度已用完: userId={} 上限={}", userId, freeTotalLimit);
            return false;
        }
        log.info("库存识别额度预占: userId={} 占用第{}次（上限{}）", userId, n, freeTotalLimit);
        return true;
    }

    /**
     * 退回一个名额（识别失败/没认出时调用，这一次不扣免费次数）。会员无名额可退。
     */
    public void refund(Long userId) {
        if (userId == null || isMember(userId)) {
            return;
        }
        Long n = redisTemplate.opsForValue().decrement(keyOf(userId));
        if (n != null && n < 0) {
            redisTemplate.opsForValue().set(keyOf(userId), "0");
        }
        log.info("库存识别额度退回: userId={} 退回后={}", userId, n == null ? 0 : Math.max(n, 0));
    }
}
