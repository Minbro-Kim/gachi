package com.gachi.user.util;

import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class NicknameGenerator {

  private static final String[] ADJECTIVES = {"졸린","재밌는","게으른","심심한","즐거운","애교쟁이"};
  private static final String[] NOUNS = {"고양이","강아지","사자","늑대","살쾡이","코알라","오리","호랑이"};

  public String generate(){
    ThreadLocalRandom random = ThreadLocalRandom.current();
    return ADJECTIVES[random.nextInt(ADJECTIVES.length)]
        + "_"
        + NOUNS[random.nextInt(NOUNS.length)]
        + "_"
        + random.nextInt(1000,10000);
  }
}
