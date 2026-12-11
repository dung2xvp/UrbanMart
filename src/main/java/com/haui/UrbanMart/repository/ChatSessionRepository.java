package com.haui.UrbanMart.repository;

import com.haui.UrbanMart.entity.ChatSession;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChatSessionRepository extends JpaRepository<ChatSession, String> {

    List<ChatSession> findByCustomerIdOrderByUpdatedAtDesc(UUID customerId, Pageable pageable);
}
