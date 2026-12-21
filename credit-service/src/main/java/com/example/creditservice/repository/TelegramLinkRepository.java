package com.example.creditservice.repository;

import com.example.creditservice.domain.TelegramLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, String> {

    Optional<TelegramLink> findByOwnerId(String ownerId);

    void deleteByOwnerId(String ownerId);
}
