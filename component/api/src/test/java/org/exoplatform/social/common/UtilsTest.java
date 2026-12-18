/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package org.exoplatform.social.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;

import org.junit.jupiter.api.Test;

class UtilsTest {

  @Test
  void testReadableAddressIsTheNameInLowerCaseWithHyphens() {
    assertEquals("weekly-news", Utils.toReadableAddress("Weekly News"));
    assertEquals("q4-2026", Utils.toReadableAddress("Q4 2026"));
  }

  @Test
  void testReadableAddressKeepsAnAccentedLetterWithoutItsAccent() {
    assertEquals("lettre-d-ete-2026", Utils.toReadableAddress("Lettre d'été 2026"));
    assertEquals("aeiou-cn", Utils.toReadableAddress("ÀÉÎÕÜ Çñ"));
  }

  @Test
  void testReadableAddressWritesItsSixSpecialLettersAsPlainLetters() {
    assertEquals("meilleurs-voeux-2027", Utils.toReadableAddress("Meilleurs vœux 2027"));
    assertEquals("oeuvres-sociales", Utils.toReadableAddress("Œuvres sociales"));
    assertEquals("strasse", Utils.toReadableAddress("Straße"));
    assertEquals("aero-lodz-dorde", Utils.toReadableAddress("Ærø Łódź Đorđe"));
  }

  /**
   * A soft hyphen, a zero-width space or joiner, a direction mark: a name
   * pasted from a page or a document may carry one. Each is removed, so the
   * word it sits in stays whole.
   */
  @Test
  void testReadableAddressRemovesAFormatCharacterInsideAWord() {
    assertEquals("newsletter", Utils.toReadableAddress("News\u00ADletter"));
    assertEquals("newsletter", Utils.toReadableAddress("News\u200Bletter"));
    assertEquals("newsletter", Utils.toReadableAddress("News\u200Dletter"));
    assertEquals("weeklynews", Utils.toReadableAddress("Weekly\u200ENews"));
    assertEquals("weeklynews", Utils.toReadableAddress("Weekly\u200FNews"));
  }

  @Test
  void testReadableAddressReplacesARunOfOtherCharactersByOneHyphen() {
    assertEquals("hr-finance-news", Utils.toReadableAddress("HR & Finance: news!"));
    assertEquals("weekly-news", Utils.toReadableAddress("Weekly  --  News"));
    assertEquals("my-news", Utils.toReadableAddress("my_news"));
  }

  @Test
  void testReadableAddressHasNoHyphenAtEitherEnd() {
    assertEquals("hello", Utils.toReadableAddress("  -Hello-  "));
    assertEquals("news", Utils.toReadableAddress("(News)"));
  }

  @Test
  void testReadableAddressIsEmptyWhenTheNameLeavesNoLetterOrDigit() {
    assertEquals("", Utils.toReadableAddress("!!!"));
    assertEquals("", Utils.toReadableAddress("新闻"));
    assertEquals("", Utils.toReadableAddress("أخبار"));
    assertEquals("", Utils.toReadableAddress("   "));
    assertEquals("", Utils.toReadableAddress(""));
    assertEquals("", Utils.toReadableAddress(null));
  }

  /**
   * The lower case is the same on every server: under a Turkish default
   * locale, "I" would otherwise become a dotless i, which the rule drops.
   */
  @Test
  void testReadableAddressDoesNotDependOnTheServerLocale() {
    Locale defaultLocale = Locale.getDefault();
    Locale.setDefault(Locale.forLanguageTag("tr-TR"));
    try {
      assertEquals("title-istanbul", Utils.toReadableAddress("TITLE İstanbul"));
    } finally {
      Locale.setDefault(defaultLocale);
    }
  }

}
