package com.gachi.user.util;

import static org.assertj.core.api.Assertions.assertThat;


import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NicknameGeneratorTest {

  private final NicknameGenerator nicknameGenerator = new NicknameGenerator();

  @Test
  @DisplayName("한글_한글_4자리 숫자 형식으로 닉네임을 생성한다.")
  void generate_nickname() {
    String nickname = nicknameGenerator.generate();
    assertThat(nickname).matches("^[가-힣]+_[가-힣]+_\\d{4}$");
  }
}