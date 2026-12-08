package com.gachi.user.repository;

import com.gachi.auth.oauth2.enums.Provider;
import com.gachi.user.entity.SocialAccount;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, UUID> {
  boolean existsByUserId(UUID userId);
  Optional<SocialAccount> findByUserId(UUID userId);
  Optional<SocialAccount> findByProviderAndProviderId(Provider provider, String providerId);
}
