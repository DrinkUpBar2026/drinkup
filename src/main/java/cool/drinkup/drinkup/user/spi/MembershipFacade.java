package cool.drinkup.drinkup.user.spi;

/**
 * 会员能力对外接口（供 iap 等模块开通/查询会员）。
 * 会员状态存于 User，本接口是其它模块访问该状态的唯一入口。
 */
public interface MembershipFacade {

    /**
     * 查询会员状态
     */
    MembershipDTO getMembership(Long userId);

    /**
     * 为用户顺延会员时长。
     * 到期时间从「max(当前到期时间, 现在)」起再加 days 天，实现未到期时叠加续命。
     *
     * @param userId 用户 ID
     * @param days   顺延天数（月≈30，年≈365）
     * @return 顺延后的会员状态
     */
    MembershipDTO extendMembership(Long userId, int days);
}
