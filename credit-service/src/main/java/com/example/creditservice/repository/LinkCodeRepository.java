package com.example.creditservice.repository;

import com.example.creditservice.domain.LinkCode;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkCodeRepository extends JpaRepository<LinkCode, String> {

    void deleteByOwnerId(String ownerId);
}
