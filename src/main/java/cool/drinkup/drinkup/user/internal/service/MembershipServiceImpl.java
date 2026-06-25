package cool.drinkup.drinkup.user.internal.service;

import cool.drinkup.drinkup.user.internal.model.User;
import cool.drinkup.drinkup.user.internal.repository.UserRepository;
import cool.drinkup.drinkup.user.spi.MembershipDTO;
import cool.drinkup.drinkup.user.spi.MembershipFacade;
import jakarta.persistence.EntityNotFoundException;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MembershipServiceImpl implements MembershipFacade {

    private final UserRepository userRepository;

    @Override
    public MembershipDTO getMembership(Long userId) {
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("用户不存在: " + userId));
        return toDto(user);
    }

    @Override
    @Transactional
    public MembershipDTO extendMembership(Long userId, int days) {
        if (days <= 0) {
            throw new IllegalArgumentException("顺延天数必须为正: " + days);
        }
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("用户不存在: " + userId));

        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        ZonedDateTime base = user.getProExpireAt() != null && user.getProExpireAt().isAfter(now)
                ? user.getProExpireAt()
                : now;
        ZonedDateTime newExpire = base.plusDays(days);
        user.setProExpireAt(newExpire);
        userRepository.save(user);
        log.info("会员顺延: userId={} +{}天 -> {}", userId, days, newExpire);
        return toDto(user);
    }

    private MembershipDTO toDto(User user) {
        return new MembershipDTO(user.isMembershipActive(), user.getProExpireAt());
    }
}
