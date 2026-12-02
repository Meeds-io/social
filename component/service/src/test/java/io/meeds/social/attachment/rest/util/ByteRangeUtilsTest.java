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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import io.meeds.social.attachment.rest.model.ByteRange;

public class ByteRangeUtilsTest {

  private static final long LENGTH = 1000;

  @Test
  public void aRangeInsideTheFileIsReadWithItsTwoBounds() {
    assertEquals(new ByteRange(100, 199), ByteRangeUtils.parse("bytes=100-199", LENGTH));
    assertEquals(100, ByteRangeUtils.parse("bytes=100-199", LENGTH).length());
    assertEquals(new ByteRange(0, 0), ByteRangeUtils.parse("bytes=0-0", LENGTH));
    assertEquals(new ByteRange(999, 999), ByteRangeUtils.parse(" bytes=999-999 ", LENGTH));
  }

  @Test
  public void anOpenEndedRangeEndsWithTheFile() {
    assertEquals(new ByteRange(100, 999), ByteRangeUtils.parse("bytes=100-", LENGTH));
    assertEquals(new ByteRange(0, 999), ByteRangeUtils.parse("bytes=0-", LENGTH));
  }

  @Test
  public void aLastByteAfterTheEndIsBroughtBackToIt() {
    assertEquals(new ByteRange(900, 999), ByteRangeUtils.parse("bytes=900-5000", LENGTH));
  }

  @Test
  public void aSuffixRangeCountsFromTheEnd() {
    assertEquals(new ByteRange(900, 999), ByteRangeUtils.parse("bytes=-100", LENGTH));
    assertEquals(new ByteRange(0, 999), ByteRangeUtils.parse("bytes=-5000", LENGTH));
  }

  @Test
  public void aRangeOutsideTheFileIsNotSatisfiable() {
    assertSame(ByteRange.UNSATISFIABLE, ByteRangeUtils.parse("bytes=1000-", LENGTH));
    assertSame(ByteRange.UNSATISFIABLE, ByteRangeUtils.parse("bytes=1000-1200", LENGTH));
    assertSame(ByteRange.UNSATISFIABLE, ByteRangeUtils.parse("bytes=-0", LENGTH));
    assertSame(ByteRange.UNSATISFIABLE, ByteRangeUtils.parse("bytes=0-", 0));
    assertSame(ByteRange.UNSATISFIABLE, ByteRangeUtils.parse("bytes=-10", 0));
    assertFalse(ByteRange.UNSATISFIABLE.satisfiable());
    assertTrue(new ByteRange(0, 1).satisfiable());
  }

  @Test
  public void whatIsNoSingleByteRangeAsksForTheWholeFile() {
    assertNull(ByteRangeUtils.parse(null, LENGTH));
    assertNull(ByteRangeUtils.parse("", LENGTH));
    assertNull(ByteRangeUtils.parse("bytes=0-99,200-299", LENGTH));
    assertNull(ByteRangeUtils.parse("items=0-99", LENGTH));
    assertNull(ByteRangeUtils.parse("bytes=-", LENGTH));
    assertNull(ByteRangeUtils.parse("bytes=200-100", LENGTH));
    assertNull(ByteRangeUtils.parse("bytes=a-b", LENGTH));
    assertNull(ByteRangeUtils.parse("bytes=99999999999999999999-", LENGTH));
  }

  @Test
  public void aRangeIsConditionedByTheTagTheClientHolds() {
    assertTrue(ByteRangeUtils.matches(null, "12-0x0"));
    assertTrue(ByteRangeUtils.matches("", "12-0x0"));
    assertTrue(ByteRangeUtils.matches("\"12-0x0\"", "12-0x0"));
    assertFalse(ByteRangeUtils.matches("\"11-0x0\"", "12-0x0"));
    assertFalse(ByteRangeUtils.matches("12-0x0", "12-0x0"));
    assertFalse(ByteRangeUtils.matches("W/\"12-0x0\"", "12-0x0"));
    assertFalse(ByteRangeUtils.matches("Wed, 21 Oct 2026 07:28:00 GMT", "12-0x0"));
  }

}
