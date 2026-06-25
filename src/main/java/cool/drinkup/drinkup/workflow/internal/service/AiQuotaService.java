package cool.drinkup.drinkup.workflow.internal.service;

import cool.drinkup.drinkup.user.spi.MembershipFacade;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * AI 酒单生成的免费额度控制：
 * 免费用户每天有限次数（只统计成功生成），会员不受限。
 * 计数用 Redis，key 含日期，自然按天重置。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiQuotaService {

    private final StringRedisTemplate redisTemplate;
    private final MembershipFacade membershipFacade;

    @Value("${drinkup.quota.free-daily-ai:2}")
    private int freeDailyLimit;

    private String keyOf(Long userId) {
        String day = LocalDate.now(ZoneOffset.UTC).toString(); // yyyy-MM-dd
        return "ai_quota:" + userId + ":" + day;
    }

    /**
     * 是否应拦截本次生成（true=拦截，需引导付费）。
     * 会员永远放行；免费用户当日成功次数达到上限则拦截。
     */
    public boolean isBlocked(Long userId) {
        if (userId == null) {
            return false;
        }
        if (membershipFacade.getMembership(userId).pro()) {
            return false;
        }
        String value = redisTemplate.opsForValue().get(keyOf(userId));
        int used = value == null ? 0 : Integer.parseInt(value);
        return used >= freeDailyLimit;
    }

    /**
     * 记一次成功生成（+1）。仅应在酒卡确实成功生成后调用。
     * 会员不计数（无意义）。
     */
    public void recordSuccess(Long userId) {
        if (userId == null || membershipFacade.getMembership(userId).pro()) {
            return;
        }
        String key = keyOf(userId);
        Long used = redisTemplate.opsForValue().increment(key);
        // key 含日期天然按天重置，给 2 天兜底过期即可
        redisTemplate.expire(key, Duration.ofDays(2));
        log.info("AI额度计数: userId={} 今日已用={}", userId, used);
    }
}
