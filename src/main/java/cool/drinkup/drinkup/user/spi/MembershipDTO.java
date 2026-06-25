package cool.drinkup.drinkup.user.spi;

import java.time.ZonedDateTime;

/**
 * 会员状态数据载体（跨模块）
 *
 * @param pro          当前是否为有效会员
 * @param proExpireAt  会员到期时间（UTC），非会员为 null
 */
public record MembershipDTO(boolean pro, ZonedDateTime proExpireAt) {}
