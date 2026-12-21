/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package org.exoplatform.social.core.attachment.util;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.social.attachment.model.ImageFrame;

/**
 * Converts the display properties of an image attachment — alternative text,
 * format, link, orientation and frame — to and from the properties of its
 * attachment metadata item, and refuses a value outside what the views render.
 * The orientation and the frame values reach a style attribute and the script
 * of the views that print the attachment, hence the closed value sets.
 */
public final class AttachmentImagePropertiesUtils {

  public static final String        ALT_TEXT                      = "alt";

  public static final String        FORMAT                        = "format";

  public static final String        LINK_URL                      = "linkUrl";

  public static final String        LINK_TARGET                   = "linkTarget";

  public static final String        ORIENTATION                   = "orientation";

  public static final String        FRAME_COLOR                   = "frameColor";

  public static final String        FRAME_BACKGROUND_COLOR        = "frameBackgroundColor";

  public static final String        FRAME_ACCENT_COLOR            = "frameAccentColor";

  public static final String        FRAME_ACCENT_POSITION         = "frameAccentPosition";

  public static final String        FRAME_RADIUS                  = "frameRadius";

  public static final String        FRAME_MARGIN_TOP              = "frameMarginTop";

  public static final String        FRAME_MARGIN_RIGHT            = "frameMarginRight";

  public static final String        FRAME_MARGIN_BOTTOM           = "frameMarginBottom";

  public static final String        FRAME_MARGIN_LEFT             = "frameMarginLeft";

  public static final List<String>  ORIENTATIONS                  = List.of("horizontal", "vertical");

  public static final List<String>  FRAME_COLORS                  = List.of("light", "dark");

  public static final List<String>  ACCENT_POSITIONS              = List.of("bottom-right", "bottom-left", "none");

  /** The largest radius and margin, in px */
  public static final int           MAX_FRAME_SIZE                = 200;

  /** The prefix of every message code this class refuses a value with */
  public static final String        MESSAGE_PREFIX                = "attachment.image.";

  public static final String        INVALID_ORIENTATION_MESSAGE   = "attachment.image.invalidOrientation";

  public static final String        INVALID_FRAME_COLOR_MESSAGE   = "attachment.image.invalidFrameColor";

  public static final String        INVALID_COLOR_MESSAGE         = "attachment.image.invalidColor";

  public static final String        INVALID_ACCENT_POSITION_MESSAGE = "attachment.image.invalidAccentPosition";

  public static final String        INVALID_FRAME_SIZE_MESSAGE    = "attachment.image.invalidFrameSize";

  private static final Pattern      COLOR_PATTERN                 = Pattern.compile("^#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?$");

  private AttachmentImagePropertiesUtils() {
    // Utility class
  }

  /**
   * @param altText the alternative text
   * @param format the format
   * @param linkUrl the link URL
   * @param linkTarget the link target
   * @param orientation the orientation
   * @param frame the frame
   * @return the metadata properties holding each non blank value
   */
  public static Map<String, String> toProperties(String altText, // NOSONAR
                                                 String format,
                                                 String linkUrl,
                                                 String linkTarget,
                                                 String orientation,
                                                 ImageFrame frame) {
    Map<String, String> properties = new HashMap<>();
    putIfNotBlank(properties, ALT_TEXT, altText);
    putIfNotBlank(properties, FORMAT, format);
    putIfNotBlank(properties, LINK_URL, linkUrl);
    putIfNotBlank(properties, LINK_TARGET, linkTarget);
    putIfNotBlank(properties, ORIENTATION, orientation);
    if (frame != null) {
      putIfNotBlank(properties, FRAME_COLOR, frame.getFrameColor());
      putIfNotBlank(properties, FRAME_BACKGROUND_COLOR, frame.getBackgroundColor());
      putIfNotBlank(properties, FRAME_ACCENT_COLOR, frame.getAccentColor());
      putIfNotBlank(properties, FRAME_ACCENT_POSITION, frame.getAccentPosition());
      putIfNotNull(properties, FRAME_RADIUS, frame.getRadius());
      putIfNotNull(properties, FRAME_MARGIN_TOP, frame.getMarginTop());
      putIfNotNull(properties, FRAME_MARGIN_RIGHT, frame.getMarginRight());
      putIfNotNull(properties, FRAME_MARGIN_BOTTOM, frame.getMarginBottom());
      putIfNotNull(properties, FRAME_MARGIN_LEFT, frame.getMarginLeft());
    }
    return properties;
  }

  /**
   * @param properties the metadata properties of an attachment
   * @return the frame they store, null when they store no frame property
   */
  public static ImageFrame toFrame(Map<String, String> properties) {
    if (properties == null) {
      return null;
    }
    ImageFrame frame = new ImageFrame();
    boolean stored = readText(properties, FRAME_COLOR, frame::setFrameColor);
    stored |= readText(properties, FRAME_BACKGROUND_COLOR, frame::setBackgroundColor);
    stored |= readText(properties, FRAME_ACCENT_COLOR, frame::setAccentColor);
    stored |= readText(properties, FRAME_ACCENT_POSITION, frame::setAccentPosition);
    stored |= readSize(properties, FRAME_RADIUS, frame::setRadius);
    stored |= readSize(properties, FRAME_MARGIN_TOP, frame::setMarginTop);
    stored |= readSize(properties, FRAME_MARGIN_RIGHT, frame::setMarginRight);
    stored |= readSize(properties, FRAME_MARGIN_BOTTOM, frame::setMarginBottom);
    stored |= readSize(properties, FRAME_MARGIN_LEFT, frame::setMarginLeft);
    return stored ? frame : null;
  }

  /**
   * @param orientation the orientation to store, null or blank for none
   * @param frame the frame to store, null for none
   * @throws IllegalArgumentException with the message code of the first value
   *           the views cannot render
   */
  public static void checkImageProperties(String orientation, ImageFrame frame) {
    if (StringUtils.isNotBlank(orientation) && !ORIENTATIONS.contains(orientation)) {
      throw new IllegalArgumentException(INVALID_ORIENTATION_MESSAGE);
    }
    if (frame == null) {
      return;
    }
    if (StringUtils.isNotBlank(frame.getFrameColor()) && !FRAME_COLORS.contains(frame.getFrameColor())) {
      throw new IllegalArgumentException(INVALID_FRAME_COLOR_MESSAGE);
    }
    checkColor(frame.getBackgroundColor());
    checkColor(frame.getAccentColor());
    if (StringUtils.isNotBlank(frame.getAccentPosition()) && !ACCENT_POSITIONS.contains(frame.getAccentPosition())) {
      throw new IllegalArgumentException(INVALID_ACCENT_POSITION_MESSAGE);
    }
    checkSize(frame.getRadius());
    checkSize(frame.getMarginTop());
    checkSize(frame.getMarginRight());
    checkSize(frame.getMarginBottom());
    checkSize(frame.getMarginLeft());
  }

  /**
   * @param color a color
   * @return whether it is a color the frame stores: {@code #RRGGBB} or
   *         {@code #RRGGBBAA}
   */
  public static boolean isColor(String color) {
    return color != null && COLOR_PATTERN.matcher(color).matches();
  }

  private static void checkColor(String color) {
    if (StringUtils.isNotBlank(color) && !isColor(color)) {
      throw new IllegalArgumentException(INVALID_COLOR_MESSAGE);
    }
  }

  private static void checkSize(Integer size) {
    if (size != null && (size < 0 || size > MAX_FRAME_SIZE)) {
      throw new IllegalArgumentException(INVALID_FRAME_SIZE_MESSAGE);
    }
  }

  private static void putIfNotBlank(Map<String, String> properties, String key, String value) {
    if (StringUtils.isNotBlank(value)) {
      properties.put(key, value);
    }
  }

  private static void putIfNotNull(Map<String, String> properties, String key, Integer value) {
    if (value != null) {
      properties.put(key, String.valueOf(value));
    }
  }

  private static boolean readText(Map<String, String> properties, String key, Consumer<String> setter) {
    return read(properties, key, Function.identity(), setter);
  }

  private static boolean readSize(Map<String, String> properties, String key, Consumer<Integer> setter) {
    return read(properties, key, AttachmentImagePropertiesUtils::parseSize, setter);
  }

  private static <T> boolean read(Map<String, String> properties,
                                  String key,
                                  Function<String, T> parser,
                                  Consumer<T> setter) {
    String value = properties.get(key);
    if (StringUtils.isBlank(value)) {
      return false;
    }
    T parsed = parser.apply(value);
    if (parsed == null) {
      return false;
    }
    setter.accept(parsed);
    return true;
  }

  private static Integer parseSize(String value) {
    try {
      return Integer.valueOf(value.trim());
    } catch (NumberFormatException e) {
      return null;
    }
  }

}
