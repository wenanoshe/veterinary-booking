package com.deltavet.repository;

import com.deltavet.model.UserAccount;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByUsername(String username);

    Optional<UserAccount> findByClientId(Long clientId);

    boolean existsByUsername(String username);
}
