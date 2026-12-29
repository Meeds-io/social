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
package org.exoplatform.social.core.jpa.storage.dao.jpa;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.LongStream;

import org.junit.Test;

/**
 * The limit of memory. The other rules are tested with the pages of the streams
 */
public class ShortStreamsTest {

  @Test
  public void testAllStreamsAreForgottenOnceTooMany() {
    ShortStreams shortStreams = new ShortStreams(() -> 0);
    LongStream.rangeClosed(1, 10000).forEach(id -> shortStreams.keep(Set.of(id), 5));
    assertTrue(shortStreams.isShort(Set.of(1L), 6));
    assertTrue(shortStreams.isShort(Set.of(10000L), 6));

    shortStreams.keep(Set.of(10001L), 5);
    assertFalse(shortStreams.isShort(Set.of(1L), 6));
    assertFalse(shortStreams.isShort(Set.of(10000L), 6));
    assertTrue(shortStreams.isShort(Set.of(10001L), 6));
  }

  @Test
  public void testOwnersAreKeptAsTheyWere() {
    ShortStreams shortStreams = new ShortStreams(() -> 0);
    Set<Long> ownerIds = new HashSet<>(Set.of(1L));
    shortStreams.keep(ownerIds, 5);
    ownerIds.add(2L);
    assertTrue(shortStreams.isShort(Set.of(1L), 6));
    assertFalse(shortStreams.isShort(Set.of(1L, 2L), 6));
  }

}
