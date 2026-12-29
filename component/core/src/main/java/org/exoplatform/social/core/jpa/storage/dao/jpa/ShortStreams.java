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

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * The number of items of the streams that hold fewer of them than the newest
 * items asked for a page: all their posts are then read at once. An entry only
 * chooses between two reads that give the same page, so a wrong or an old one
 * costs time, never a post: each server keeps its own entries, and a new post
 * changes none of them
 */
class ShortStreams {

  /**
   * How long a number of items is used, in milliseconds: a stream grows by few
   * items in ten minutes
   */
  private static final long                 PERIOD      = 10 * 60 * 1000L;

  /**
   * A stream of more owners is the one of a single viewer, and rarely short
   */
  private static final int                  MAX_OWNERS  = 10;

  private static final int                  MAX_STREAMS = 10000;

  private final Map<Set<Long>, ItemsNumber> itemsNumbers = new ConcurrentHashMap<>();

  private final LongSupplier                clock;

  /**
   * @param clock gives the current time in milliseconds
   */
  ShortStreams(LongSupplier clock) {
    this.clock = clock;
  }

  /**
   * @return true when the items of these owners are known to be fewer than the
   *         limit
   */
  boolean isShort(Set<Long> itemOwnerIds, int itemsLimit) {
    ItemsNumber itemsNumber = itemsNumbers.computeIfPresent(itemOwnerIds, (ids, kept) -> isExpired(kept) ? null : kept);
    return itemsNumber != null && itemsNumber.value() < itemsLimit;
  }

  void keep(Set<Long> itemOwnerIds, long itemsNumber) {
    if (itemOwnerIds.size() > MAX_OWNERS) {
      return;
    }
    if (itemsNumbers.size() >= MAX_STREAMS) {
      itemsNumbers.clear();
    }
    itemsNumbers.put(Set.copyOf(itemOwnerIds), new ItemsNumber(itemsNumber, clock.getAsLong()));
  }

  private boolean isExpired(ItemsNumber itemsNumber) {
    return clock.getAsLong() - itemsNumber.time() >= PERIOD;
  }

  private record ItemsNumber(long value, long time) {
  }

}
