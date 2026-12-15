package com.gachi.auth.oauth2;

import com.gachi.auth.exception.AuthErrorCode;
import com.gachi.auth.oauth2.enums.Provider;
import com.gachi.auth.oauth2.info.OAuth2UserInfo;
import com.gachi.user.entity.SocialAccount;
import com.gachi.user.entity.User;
import com.gachi.user.enums.Role;
import com.gachi.user.repository.SocialAccountRepository;
import com.gachi.user.repository.UserRepository;
import com.gachi.user.util.NicknameGenerator;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OAuth2UserSyncService {

  private final UserRepository userRepository;
  private final SocialAccountRepository socialAccountRepository;
  private final NicknameGenerator nicknameGenerator;

  @Transactional
  public UUID sync(String provider, OAuth2UserInfo oAuth2UserInfo) {
    Provider currentProvider = Provider.fromString(provider);
    String providerId = oAuth2UserInfo.getProviderId();
    String email = oAuth2UserInfo.getEmail();

    //이메일로 찾는 것이 아니라 소셜계정으로 찾기
    Optional<SocialAccount> linked = socialAccountRepository.findByProviderAndProviderId(currentProvider, providerId);
    if(linked.isPresent()) {
      User user = linked.get().getUser();
      if (user.isBlocked()) {
        oauth2Exception(AuthErrorCode.ACCOUNT_LOCKED_EXCEPTION);
      }
      return user.getId();
    }

    //자동연결 금지로 변경(현재 이메일 인증이 없어서 보안 위험)
    if(userRepository.existsByEmail(email)) {
      oauth2Exception(AuthErrorCode.DUPLICATED_ACCOUNT_EXCEPTION);
    }

    // 처음 보는 소셜 계정인 경우 소셜 로그인 정보로 새 사용자와 소셜 계정 생성(현재 생성이기때문에 블록x)
    String name = nicknameGenerator.generate();
    User user = new User(email, "", name, Role.USER);
    SocialAccount socialAccount = new SocialAccount(currentProvider, providerId, user);
    userRepository.save(user);
    socialAccountRepository.save(socialAccount);
    return user.getId();
  }

  private void oauth2Exception(AuthErrorCode errorCode) {
    throw new OAuth2AuthenticationException(new OAuth2Error(
        errorCode.getCode(),
        errorCode.getMessage(),
        null
    ));
  }
}
