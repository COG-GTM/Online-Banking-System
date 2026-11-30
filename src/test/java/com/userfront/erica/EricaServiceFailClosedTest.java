package com.userfront.erica;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.PlatformTransactionManager;

import com.userfront.dao.EricaAuditEventDao;
import com.userfront.domain.EricaAuditEvent;
import com.userfront.domain.User;

class EricaServiceFailClosedTest {

    @Test
    void auditPublishOrFailThrowsWhenSinkIsDown() {
        EricaAuditEventDao dao = mock(EricaAuditEventDao.class);
        when(dao.save(any())).thenThrow(new DataAccessResourceFailureException("down"));
        EricaAuditService audit = new EricaAuditService(dao, mock(PlatformTransactionManager.class), "test-key", "MRM-TEST");
        EricaAuditEvent event = audit.newEvent("transaction_executed", EricaIntent.LOCK_CARD, "c1", "u", "s");

        assertThatThrownBy(() -> audit.publishOrFail(event)).isInstanceOf(EricaAuditUnavailableException.class);
        audit.publish(event); // informational events never throw
    }

    @Test
    void commitFailureAlsoBlocksTheAction() {
        PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
        doThrow(new org.springframework.transaction.TransactionSystemException("commit failed")).when(txManager).commit(any());
        EricaAuditService audit = new EricaAuditService(mock(EricaAuditEventDao.class), txManager, "test-key", "MRM-TEST");
        EricaAuditEvent event = audit.newEvent("transaction_executed", EricaIntent.LOCK_CARD, "c1", "u", "s");

        assertThatThrownBy(() -> audit.publishOrFail(event)).isInstanceOf(EricaAuditUnavailableException.class);
        audit.publish(event);
    }

    @Test
    void cardIsNotLockedWhenAuditWriteFails() {
        EricaAuditService audit = mock(EricaAuditService.class);
        when(audit.newEvent(any(), any(), any(), any(), any())).thenReturn(new EricaAuditEvent());
        doThrow(new EricaAuditUnavailableException("down", null)).when(audit).publishOrFail(any());
        DebitCardService cards = mock(DebitCardService.class);
        EricaService service = new EricaService(new EricaIntentMatcher(), mock(EricaInsightService.class), cards,
                audit, Clock.systemDefaultZone(), "026009593");

        assertThatThrownBy(() -> service.setCardLocked(new User(), "session", new EricaPendingAction("LOCK_CARD", "staged-1", "c1", "u")))
                .isInstanceOf(EricaAuditUnavailableException.class);
        verify(cards, never()).setLocked(any(), anyBoolean());
    }
}
