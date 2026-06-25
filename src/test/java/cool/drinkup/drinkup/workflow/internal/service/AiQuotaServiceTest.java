package cool.drinkup.drinkup.workflow.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cool.drinkup.drinkup.user.spi.MembershipDTO;
import cool.drinkup.drinkup.user.spi.MembershipFacade;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AiQuotaServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOps;

    @Mock
    private MembershipFacade membershipFacade;

    private AiQuotaService service;

    @BeforeEach
    void setUp() {
        service = new AiQuotaService(redisTemplate, membershipFacade);
        ReflectionTestUtils.setField(service, "freeDailyLimit", 2);
    }

    private void asMember(boolean pro) {
        when(membershipFacade.getMembership(1L)).thenReturn(new MembershipDTO(pro, null));
    }

    @Test
    void member_neverBlocked() {
        asMember(true);
        assertThat(service.isBlocked(1L)).isFalse();
        // 会员不读计数
        verify(redisTemplate, never()).opsForValue();
    }

    @Test
    void freeUser_underLimit_notBlocked() {
        asMember(false);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(anyString())).thenReturn("1");
        assertThat(service.isBlocked(1L)).isFalse();
    }

    @Test
    void freeUser_atLimit_blocked() {
        asMember(false);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(anyString())).thenReturn("2");
        assertThat(service.isBlocked(1L)).isTrue();
    }

    @Test
    void freeUser_noRecordYet_notBlocked() {
        asMember(false);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(anyString())).thenReturn(null);
        assertThat(service.isBlocked(1L)).isFalse();
    }

    @Test
    void nullUser_notBlocked() {
        assertThat(service.isBlocked(null)).isFalse();
    }

    @Test
    void recordSuccess_freeUser_increments() {
        asMember(false);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(anyString())).thenReturn(1L);
        service.recordSuccess(1L);
        verify(valueOps).increment(anyString());
    }

    @Test
    void recordSuccess_member_doesNotCount() {
        asMember(true);
        service.recordSuccess(1L);
        verify(redisTemplate, never()).opsForValue();
    }
}
