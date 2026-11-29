package com.tejas.ithelpdeskagent.repository;

import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.entity.TicketEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TicketEventRepository extends JpaRepository<TicketEvent, Long> {

    List<TicketEvent> findByTicketOrderByChangedAtAsc(Ticket ticket);
}
