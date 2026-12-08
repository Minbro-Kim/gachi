package com.gachi.auth.oauth2.info;

import com.gachi.auth.oauth2.enums.Provider;
import java.util.Map;

public class KakaoUserInfo implements OAuth2UserInfo {
  private final Map<String, Object> attributes;
  private final Map<String, Object> kakaoAccount;
  private final Map<String, Object> profile;

  public KakaoUserInfo(Map<String, Object> attributes) {
    this.attributes = attributes;
    this.kakaoAccount = (Map<String, Object>) attributes.get("kakao_account");
    this.profile = (Map<String, Object>) kakaoAccount.get("profile");
  }

  @Override
  public String getProvider() {
    return Provider.KAKAO.name();
  }

  @Override
  public String getProviderId() {
    // 카카오에서는 provideId가 long으로 넘어와서 String.valueOf()로 변환
    return String.valueOf(attributes.get("id"));
  }

  @Override
  public String getEmail() {
    // 카카오 닉네임은 바뀔 수 있어서 식별에 제외(ex.카카오 닉네임 변경후 로그인하면 실패)
    // .invalid는 실제로 존재할 수 없는 예약 도메인이라 메일이라 전송x
    return "kakao_" + getProviderId() + "@kakao.invalid";
  }

  @Override
  public String getNickname() {
    return (String) profile.get("nickname");
  }
}
