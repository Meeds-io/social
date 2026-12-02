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
package io.meeds.social.attachment.rest.model;

/**
 * The part of a file a request asks for with its Range header.
 *
 * @param start index of the first byte, starting at 0
 * @param end index of the last byte, included
 * @param satisfiable false when the range is outside the file, its bounds
 *          then meaning nothing
 */
public record ByteRange(long start, long end, boolean satisfiable) {

  public static final ByteRange UNSATISFIABLE = new ByteRange(-1, -1, false);

  public ByteRange(long start, long end) {
    this(start, end, true);
  }

  public long length() {
    return end - start + 1;
  }

}
