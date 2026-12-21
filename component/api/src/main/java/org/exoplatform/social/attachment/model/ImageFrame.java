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
package org.exoplatform.social.attachment.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The frame an image attachment is shown in: the device frame color (device
 * formats only), the background behind the image, the accent block offset
 * behind the frame, the radius of the frame and the accent, and the margins
 * between the frame and the image. A null field is a setting not stored.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImageFrame implements Cloneable {

  /** {@code light} or {@code dark} */
  private String  frameColor;

  /** {@code #RRGGBB} or {@code #RRGGBBAA} */
  private String  backgroundColor;

  /** {@code #RRGGBB} or {@code #RRGGBBAA} */
  private String  accentColor;

  /** {@code bottom-right}, {@code bottom-left} or {@code none} */
  private String  accentPosition;

  /** In px */
  private Integer radius;

  /** In px */
  private Integer marginTop;

  /** In px */
  private Integer marginRight;

  /** In px */
  private Integer marginBottom;

  /** In px */
  private Integer marginLeft;

  @Override
  public ImageFrame clone() { // NOSONAR
    return new ImageFrame(frameColor,
                          backgroundColor,
                          accentColor,
                          accentPosition,
                          radius,
                          marginTop,
                          marginRight,
                          marginBottom,
                          marginLeft);
  }

}
