package cool.drinkup.drinkup.iap.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cool.drinkup.drinkup.iap.internal.config.IapProperties;
import cool.drinkup.drinkup.iap.internal.model.IapOrder;
import cool.drinkup.drinkup.iap.internal.repository.IapOrderRepository;
import cool.drinkup.drinkup.iap.internal.service.apple.AppleReceiptVerifier;
import cool.drinkup.drinkup.iap.internal.service.apple.AppleVerifyResult;
import cool.drinkup.drinkup.iap.internal.service.apple.AppleVerifyResult.AppleTransaction;
import cool.drinkup.drinkup.user.spi.MembershipDTO;
import cool.drinkup.drinkup.user.spi.MembershipFacade;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IapServiceTest {

    private static final String MONTHLY = "cool.drinkup.membership.monthly";
    private static final String BUNDLE = "com.drinkupbar.kaihe";

    @Mock
    private AppleReceiptVerifier verifier;

    @Mock
    private IapOrderRepository orderRepository;

    @Mock
    private MembershipFacade membershipFacade;

    private IapProperties properties;
    private IapService service;

    @BeforeEach
    void setUp() {
        properties = new IapProperties();
        properties.setBundleId(BUNDLE);
        properties.setProductDays(Map.of(MONTHLY, 30));
        service = new IapService(verifier, orderRepository, properties, membershipFacade);
    }

    private AppleVerifyResult validResult(String productId, String txId) {
        AppleTransaction tx = new AppleTransaction(productId, txId, ZonedDateTime.now(ZoneOffset.UTC));
        return new AppleVerifyResult(0, BUNDLE, "Production", List.of(tx));
    }

    @Test
    void happyPath_savesOrderAndExtendsMembership() {
        when(verifier.verify("r")).thenReturn(validResult(MONTHLY, "tx-1"));
        when(orderRepository.existsByAppleTransactionId("tx-1")).thenReturn(false);
        MembershipDTO expected = new MembershipDTO(true, ZonedDateTime.now(ZoneOffset.UTC).plusDays(30));
        when(membershipFacade.extendMembership(7L, 30)).thenReturn(expected);

        MembershipDTO result = service.verifyAndGrant(7L, "r", "tx-1");

        assertThat(result).isEqualTo(expected);
        ArgumentCaptor<IapOrder> captor = ArgumentCaptor.forClass(IapOrder.class);
        verify(orderRepository).save(captor.capture());
        IapOrder saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(7L);
        assertThat(saved.getAppleTransactionId()).isEqualTo("tx-1");
        assertThat(saved.getGrantedDays()).isEqualTo(30);
        verify(membershipFacade).extendMembership(7L, 30);
    }

    @Test
    void duplicateTransaction_isIdempotent_noExtend() {
        when(verifier.verify("r")).thenReturn(validResult(MONTHLY, "tx-1"));
        when(orderRepository.existsByAppleTransactionId("tx-1")).thenReturn(true);
        MembershipDTO current = new MembershipDTO(true, ZonedDateTime.now(ZoneOffset.UTC).plusDays(5));
        when(membershipFacade.getMembership(7L)).thenReturn(current);

        MembershipDTO result = service.verifyAndGrant(7L, "r", "tx-1");

        assertThat(result).isEqualTo(current);
        verify(orderRepository, never()).save(any());
        verify(membershipFacade, never()).extendMembership(any(), eq(30));
    }

    @Test
    void invalidReceiptStatus_throws() {
        when(verifier.verify("r")).thenReturn(new AppleVerifyResult(21002, BUNDLE, "Production", List.of()));
        assertThatThrownBy(() -> service.verifyAndGrant(7L, "r", null)).isInstanceOf(IapException.class);
    }

    @Test
    void bundleMismatch_throws() {
        AppleTransaction tx = new AppleTransaction(MONTHLY, "tx-1", ZonedDateTime.now(ZoneOffset.UTC));
        when(verifier.verify("r")).thenReturn(new AppleVerifyResult(0, "com.evil.app", "Production", List.of(tx)));
        assertThatThrownBy(() -> service.verifyAndGrant(7L, "r", null)).isInstanceOf(IapException.class);
    }

    @Test
    void unknownProduct_throws() {
        when(verifier.verify("r")).thenReturn(validResult("com.drinkupbar.kaihe.unknown", "tx-1"));
        assertThatThrownBy(() -> service.verifyAndGrant(7L, "r", "tx-1")).isInstanceOf(IapException.class);
    }

    @Test
    void blankReceipt_throws() {
        assertThatThrownBy(() -> service.verifyAndGrant(7L, "  ", null)).isInstanceOf(IapException.class);
    }
}
