package com.userfront.dao;

import java.util.List;

import org.springframework.data.repository.Repository;

import com.userfront.domain.EricaAuditEvent;

// Append-only: no update or delete methods are exposed.
public interface EricaAuditEventDao extends Repository<EricaAuditEvent, String> {

    EricaAuditEvent save(EricaAuditEvent event);

    List<EricaAuditEvent> findByCorrelationIdOrderByTimestampAsc(String correlationId);

    List<EricaAuditEvent> findAllByOrderByTimestampAsc();
}
