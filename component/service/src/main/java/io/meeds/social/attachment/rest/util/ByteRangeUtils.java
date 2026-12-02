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
package io.meeds.social.attachment.rest.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import io.meeds.social.attachment.rest.model.ByteRange;

public class ByteRangeUtils {

  private static final Pattern SINGLE_RANGE = Pattern.compile("bytes=(\\d{0,18})-(\\d{0,18})");

  private ByteRangeUtils() {
    // Utils class
  }

  /**
   * Reads the single range of a Range header.
   *
   * @param header value of the Range header
   * @param length size of the file
   * @return the range asked, {@link ByteRange#UNSATISFIABLE} when it is
   *         outside the file, or null when the whole file is to be answered:
   *         no header, another unit than bytes, several ranges or a form that
   *         is no range
   */
  public static ByteRange parse(String header, long length) {
    if (StringUtils.isBlank(header)) {
      return null;
    }
    Matcher matcher = SINGLE_RANGE.matcher(header.trim());
    if (!matcher.matches()) {
      return null;
    }
    String first = matcher.group(1);
    String last = matcher.group(2);
    if (first.isEmpty() && last.isEmpty()) {
      return null;
    } else if (first.isEmpty()) {
      long suffix = Long.parseLong(last);
      return suffix == 0 || length == 0 ? ByteRange.UNSATISFIABLE : new ByteRange(Math.max(length - suffix, 0), length - 1);
    }
    long start = Long.parseLong(first);
    long end = last.isEmpty() ? length - 1 : Math.min(Long.parseLong(last), length - 1);
    if (!last.isEmpty() && Long.parseLong(last) < start) {
      return null;
    }
    return start >= length ? ByteRange.UNSATISFIABLE : new ByteRange(start, end);
  }

  /**
   * @param ifRange value of the If-Range header
   * @param eTag entity tag of the file, unquoted
   * @return true when the range may be answered: no condition, or the tag the
   *         client holds is the file's
   */
  public static boolean matches(String ifRange, String eTag) {
    return StringUtils.isBlank(ifRange) || ifRange.trim().equals("\"" + eTag + "\"");
  }

}
