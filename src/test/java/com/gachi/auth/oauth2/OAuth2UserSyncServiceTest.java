package com.gachi.auth.oauth2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OAuth2UserSyncServiceTest {

  @Mock
  private UserRepository userRepository;

  @Mock
  private SocialAccountRepository socialAccountRepository;

  @Mock
  private OAuth2UserInfo oAuth2UserInfo;

  @Mock
  private NicknameGenerator nicknameGenerator;

  @Test
  @DisplayName("가입된 사용자가 없으면 사용자와 소셜 계정을 함께 생성한다")
  void sync_creates_user_and_social_account_when_user_not_found() {
    // Given
    OAuth2UserSyncService syncService = new OAuth2UserSyncService(userRepository, socialAccountRepository, nicknameGenerator);
    UUID savedUserId = UUID.randomUUID();
    givenUserInfo("google", "google-provider-id", "tester@example.com");
    given(nicknameGenerator.generate()).willReturn("test_name_1234");
    doAnswer(invocation -> {
      User user = invocation.getArgument(0);
      ReflectionTestUtils.setField(user, "id", savedUserId);
      return user;
    }).when(userRepository).save(any(User.class));

    // When
    UUID userId = syncService.sync("google", oAuth2UserInfo);

    // Then
    assertThat(userId).isEqualTo(savedUserId);

    ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
    ArgumentCaptor<SocialAccount> socialAccountCaptor = ArgumentCaptor.forClass(SocialAccount.class);
    verify(userRepository).save(userCaptor.capture());
    verify(socialAccountRepository).save(socialAccountCaptor.capture());

    User savedUser = userCaptor.getValue();
    SocialAccount savedSocialAccount = socialAccountCaptor.getValue();

    assertThat(savedUser.getEmail()).isEqualTo("tester@example.com");
    assertThat(savedUser.getName()).isEqualTo("test_name_1234");
    assertThat(savedUser.getRole()).isEqualTo(Role.USER);
    assertThat(savedSocialAccount.getProvider()).isEqualTo(Provider.GOOGLE);
    assertThat(savedSocialAccount.getProviderId()).isEqualTo("google-provider-id");
    assertThat(savedSocialAccount.getUser()).isSameAs(savedUser);
  }

  @Test
  @DisplayName("같은 이메일 계정이 있으면 로그인 실패(DUPLICATED_ACCOUNT)")
  void fail_social_account_login_when_user_exists_with_same_email() {
    // Given
    OAuth2UserSyncService syncService = new OAuth2UserSyncService(userRepository, socialAccountRepository,nicknameGenerator);
    givenUserInfo("kakao", "kakao-provider-id", "tester@example.com");
    given(userRepository.existsByEmail("tester@example.com")).willReturn(true);
    // When
    // Then
    assertThatThrownBy(() -> syncService.sync("kakao", oAuth2UserInfo))
        .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
            assertThat(exception.getError().getErrorCode())
                .isEqualTo(AuthErrorCode.DUPLICATED_ACCOUNT_EXCEPTION.getCode())
        );
    verify(userRepository, never()).save(any(User.class));
    verify(socialAccountRepository, never()).save(any(SocialAccount.class));
  }

  @Test
  @DisplayName("같은 provider로 이미 연동된 사용자는 기존 사용자 ID를 반환한다")
  void sync_returns_user_id_when_same_provider_already_linked() {
    // Given
    OAuth2UserSyncService syncService = new OAuth2UserSyncService(userRepository, socialAccountRepository,nicknameGenerator);
    UUID userId = UUID.randomUUID();
    User user = user("tester@example.com", Role.USER, false, userId);
    SocialAccount socialAccount = new SocialAccount(Provider.GOOGLE, "google-provider-id", user);
    givenUserInfo("google", "google-provider-id", "tester@example.com");
    given(socialAccountRepository.findByProviderAndProviderId(Provider.GOOGLE,"google-provider-id"))
        .willReturn(Optional.of(socialAccount));
    // When
    UUID result = syncService.sync("google", oAuth2UserInfo);

    // Then
    assertThat(result).isEqualTo(userId);
    verify(userRepository, never()).save(any(User.class));
    verify(socialAccountRepository, never()).save(any(SocialAccount.class));
    verify(nicknameGenerator, never()).generate();
  }

  @Test
  @DisplayName("연동되지 않은 소셜 계정이 기존 이메일과 같으면 로그인 실패 예외를 던진다")
  void sync_throws_oauth2_exception_when_same_email_exits() {
    // Given
    OAuth2UserSyncService syncService = new OAuth2UserSyncService(userRepository, socialAccountRepository,nicknameGenerator);
    givenUserInfo("google", "other-google-sub", "tester@example.com");
    given(userRepository.existsByEmail("tester@example.com")).willReturn(true);

    // When & Then
    assertThatThrownBy(() -> syncService.sync("google", oAuth2UserInfo))
        .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
            assertThat(exception.getError().getErrorCode())
                .isEqualTo(AuthErrorCode.DUPLICATED_ACCOUNT_EXCEPTION.getCode())
        );

    verify(socialAccountRepository, never()).save(any(SocialAccount.class));
  }

  @Test
  @DisplayName("연동 계정의 잠금 사용자는 OAuth2 로그인 실패 예외를 던진다")
  void sync_throws_oauth2_exception_when_user_is_locked() {
    // Given
    OAuth2UserSyncService syncService = new OAuth2UserSyncService(userRepository, socialAccountRepository,nicknameGenerator);
    User lockedUser = user("tester@example.com", Role.USER, true, UUID.randomUUID());
    SocialAccount account = new SocialAccount(Provider.GOOGLE, "google-provider-id", lockedUser);
    givenUserInfo("google", "google-provider-id", "tester@example.com");
    given(socialAccountRepository.findByProviderAndProviderId(Provider.GOOGLE,"google-provider-id"))
        .willReturn(Optional.of(account));
    // When & Then
    assertThatThrownBy(() -> syncService.sync("google", oAuth2UserInfo))
        .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
            assertThat(exception.getError().getErrorCode())
                .isEqualTo(AuthErrorCode.ACCOUNT_LOCKED_EXCEPTION.getCode())
        );

    verify(userRepository, never()).existsByEmail(anyString());
    verify(socialAccountRepository, never()).save(any(SocialAccount.class));
  }

  @Test
  @DisplayName("이미 다른 provider로 연동된 사용자는 OAuth2 로그인 실패 예외를 던진다")
  void sync_throws_oauth2_exception_when_user_linked_with_different_provider() {
    // Given
    OAuth2UserSyncService syncService = new OAuth2UserSyncService(userRepository, socialAccountRepository,nicknameGenerator);
    givenUserInfo("kakao", "kakao-provider-id", "tester@example.com");
    given(userRepository.existsByEmail("tester@example.com")).willReturn(true);

    // When & Then
    assertThatThrownBy(() -> syncService.sync("kakao", oAuth2UserInfo))
        .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
            assertThat(exception.getError().getErrorCode())
                .isEqualTo(AuthErrorCode.DUPLICATED_ACCOUNT_EXCEPTION.getCode())
        );

    verify(socialAccountRepository, never()).save(any(SocialAccount.class));
  }

  @Test
  @DisplayName("이메일이 달라져도 provider와 providerId로 연동된 사용자로 로그인한다")
  void sync_returns_linked_user_even_if_email_changed() {
    // Given: 예전 형식 이메일로 가입된 카카오 사용자
    OAuth2UserSyncService syncService = new OAuth2UserSyncService(userRepository, socialAccountRepository,nicknameGenerator);
    UUID userId = UUID.randomUUID();
    User user = user("옛닉네임_kakao-id@kakao.com", Role.USER, false, userId);
    SocialAccount account = new SocialAccount(Provider.KAKAO, "kakao-id", user);

    // 닉네임이 바뀌어 다른 이메일이 들어와도
    givenUserInfo("kakao", "kakao-id", "kakao_kakao-id@kakao.invalid");
    given(socialAccountRepository.findByProviderAndProviderId(Provider.KAKAO, "kakao-id"))
        .willReturn(Optional.of(account));

    // When
    UUID result = syncService.sync("kakao", oAuth2UserInfo);

    // Then: 기존 사용자로 로그인되고, 새 사용자를 만들지 않는다
    assertThat(result).isEqualTo(userId);
    verify(userRepository, never()).existsByEmail(anyString());
    verify(userRepository, never()).save(any(User.class));
  }

  private void givenUserInfo(String provider, String providerId, String email) {
    given(oAuth2UserInfo.getProviderId()).willReturn(providerId);
    given(oAuth2UserInfo.getEmail()).willReturn(email);
  }

  private User user(String email, Role role, boolean locked, UUID userId) {
    User user = new User(email, "encoded-password", "tester", role);
    user.updateBlocked(locked);
    ReflectionTestUtils.setField(user, "id", userId);
    return user;
  }
}
