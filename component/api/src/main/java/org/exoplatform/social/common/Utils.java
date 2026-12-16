/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

public class Utils {

  private static final String         SIZE_SPLIT_CHAR   = "x";

  private static final String         ADDRESS_SEPARATOR = "-";

  /** Combining marks, which carry the accents, and the format characters of Unicode's category Cf, such as the soft hyphen, the zero-width space and the direction marks. */
  private static final Pattern        MARKS_AND_FORMATS = Pattern.compile("[\\p{M}\\p{Cf}]+");

  private static final Pattern        NOT_ADDRESS_CHARS = Pattern.compile("[^a-z0-9]+");

  /** The six lower-case letters an address writes as plain letters, and how it writes each. */
  private static final String[]       SPECIAL_LETTERS   = { "œ", "æ", "ß", "ø", "ł", "đ" };

  private static final String[]       PLAIN_LETTERS     = { "oe", "ae", "ss", "o", "l", "d" };

  private Utils() {
    // static class, no need to constructor, thus it's 'private'
  }

  /**
   * As the similarity is provided in the search term, we need to extract the
   * keyword that user enter in the search form
   * 
   * @param input the search value include the similarity
   * @return the search condition after process
   */
  public static String processUnifiedSearchCondition(String input) {
    if (StringUtils.isEmpty(input)) {
      return input;
    } else if (input.indexOf("~") < 0 || input.indexOf("\\~") > 0) {
      return input.trim();
    }
    StringBuilder builder = new StringBuilder();
    // The similarity is added for each word in the search condition, ex :
    // space~0.5 test~0.5
    // then we need to process each word separately
    String[] tab = input.split(" ");
    for (String s : tab) {
      if (s.isEmpty())
        continue;
      if (s.indexOf("~") > -1) {
        String searchTerm = s.substring(0, s.lastIndexOf("~"));
        builder.append(searchTerm).append(" ");
      } else {
        builder.append(s).append(" ");
      }

    }
    return builder.toString().trim();
  }

  /**
   * Filter all invalid character (anything except word, number, space and
   * search wildcard) from Space search conditional.
   * 
   * @since 1.2.2
   * @param input String
   * @return
   */

  public static String removeSpecialCharacterInSpaceFilter(String input) {
    // We don't remove the character "'" because it's a normal character in
    // french
    String result = input.replaceAll("[^\\pL\\pM\\p{Nd}\\p{Nl}\\p{Pc}[\\p{InEnclosedAlphanumerics}&&\\p{So}]\\?\\*%0-9\\']", " ");
    result = result.replaceAll("\\s+", " ");
    return result.trim();
  }

  /**
   * Utility for cleaning space name
   *
   * @param str
   * @return cleaned string
   */
  public static String cleanString(String str) {
    if (StringUtils.isBlank(str)) {
      return str;
    }

    str = Normalizer.normalize(str, Normalizer.Form.NFKD);

    // the character ? seems to not be changed to d by the transliterate
    // function

    StringBuilder cleanedStr = new StringBuilder(str.toLowerCase().trim());
    // delete special character
    char lastChar = '_';
    for (int i = cleanedStr.length() -1; i >= 0; i--) {
      char c = cleanedStr.charAt(i);
      if ((c < 'a' || c > 'z') && (c < '0' || c > '9')) {
        if (lastChar == '_') {
          cleanedStr.setCharAt(i, String.valueOf(c % 10).charAt(0));
        } else {
          lastChar = '_';
          cleanedStr.setCharAt(i, '_');
        }
      } else {
        lastChar = c;
      }
    }
    return cleanedStr.toString().toLowerCase();
  }

  /**
   * Makes the address a link shows from a name: accents and format characters
   * (Unicode's category Cf: soft hyphen, zero-width space, direction marks…)
   * removed, lower case, the letters œ, æ, ß, ø, ł and đ written oe, ae, ss,
   * o, l and d, every run of other characters replaced by one hyphen, none at
   * either end.
   * "Lettre d'été 2026" gives "lettre-d-ete-2026", "Meilleurs vœux"
   * "meilleurs-voeux". The result is not unique: the caller reads whether it
   * is taken.
   *
   * @param  name a name as typed
   * @return      the address, made of a-z, 0-9 and single hyphens; empty when
   *              the name is blank or holds no letter or digit the rule keeps
   */
  public static String toReadableAddress(String name) {
    if (StringUtils.isBlank(name)) {
      return "";
    }
    String unaccented = MARKS_AND_FORMATS.matcher(Normalizer.normalize(name, Normalizer.Form.NFD)).replaceAll("");
    String plain = StringUtils.replaceEach(unaccented.toLowerCase(Locale.ROOT), SPECIAL_LETTERS, PLAIN_LETTERS);
    String address = NOT_ADDRESS_CHARS.matcher(plain).replaceAll(ADDRESS_SEPARATOR);
    return StringUtils.strip(address, ADDRESS_SEPARATOR);
  }

  /**
   * @param  mimeType        type of the attached file
   * @param  imageDimensions size asked, as widthxheight
   * @return                 true when the file as stored answers the request:
   *                         no size is asked, one of its dimensions is zero or
   *                         the file is no image
   */
  public static boolean isOriginalFileAsked(String mimeType, String imageDimensions) {
    if (!StringUtils.contains(mimeType, "image/") || StringUtils.isBlank(imageDimensions)) {
      return true;
    }
    int[] dimension = parseDimension(imageDimensions);
    return dimension[0] == 0 || dimension[1] == 0;
  }

  public static int[] parseDimension(String size) {
    int[] dimension = new int[2];
    if (size.contains(SIZE_SPLIT_CHAR) && !size.startsWith(SIZE_SPLIT_CHAR)) {
      dimension[0] = Integer.parseInt(size.split(SIZE_SPLIT_CHAR)[0]);
    }
    if (size.contains(SIZE_SPLIT_CHAR) && !size.endsWith(SIZE_SPLIT_CHAR)) {
      dimension[1] = Integer.parseInt(size.split(SIZE_SPLIT_CHAR)[1]);
    }
    return dimension;
  }
}
