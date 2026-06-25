package cool.drinkup.drinkup.user.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cool.drinkup.drinkup.user.internal.model.User;
import cool.drinkup.drinkup.user.internal.repository.UserRepository;
import cool.drinkup.drinkup.user.spi.MembershipDTO;
import jakarta.persistence.EntityNotFoundException;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MembershipServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private MembershipServiceImpl service;

    private static User userWithExpire(ZonedDateTime expire) {
        User user = new User();
        user.setId(1L);
        user.setProExpireAt(expire);
        return user;
    }

    @Test
    void extend_fromNonMember_startsFromNow() {
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        User user = userWithExpire(null);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        MembershipDTO dto = service.extendMembership(1L, 30);

        assertThat(dto.pro()).isTrue();
        assertThat(dto.proExpireAt()).isAfter(now.plusDays(29)).isBefore(now.plusDays(31));
        verify(userRepository).save(user);
    }

    @Test
    void extend_whenActive_stacksOnExistingExpiry() {
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        ZonedDateTime currentExpire = now.plusDays(10);
        User user = userWithExpire(currentExpire);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        MembershipDTO dto = service.extendMembership(1L, 30);

        // 未到期再买应叠加：约 now+40 天
        assertThat(dto.proExpireAt()).isAfter(now.plusDays(39)).isBefore(now.plusDays(41));
    }

    @Test
    void extend_whenExpired_startsFromNow() {
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        User user = userWithExpire(now.minusDays(5));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        MembershipDTO dto = service.extendMembership(1L, 30);

        // 已过期应从现在起算，而不是从过去叠加
        assertThat(dto.proExpireAt()).isAfter(now.plusDays(29)).isBefore(now.plusDays(31));
    }

    @Test
    void extend_withNonPositiveDays_throws() {
        assertThatThrownBy(() -> service.extendMembership(1L, 0)).isInstanceOf(IllegalArgumentException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void extend_userNotFound_throws() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.extendMembership(9L, 30)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void getMembership_reflectsExpiry() {
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        when(userRepository.findById(1L)).thenReturn(Optional.of(userWithExpire(now.plusDays(3))));
        assertThat(service.getMembership(1L).pro()).isTrue();

        when(userRepository.findById(2L)).thenReturn(Optional.of(userWithExpire(now.minusDays(1))));
        assertThat(service.getMembership(2L).pro()).isFalse();
    }
}
