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
package org.exoplatform.social.rest.api;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import io.meeds.social.space.constant.SpaceMembershipStatus;

/**
 * Each membership list shows the date of its own membership row: the member
 * row for the members, the invitation for the invited users, the request for
 * the pending ones (EXO-95697).
 */
public class EntityBuilderMembershipDateTest {

  /**
   * Each list type gives its own status, whatever its case; the disabled
   * users, an unknown or a missing type read the member row.
   * Mutants: every type mapped to the member row (the invitations and
   * requests lose their date); the fallback dropped; the disabled list
   * reading a status no row has.
   */
  @Test
  public void eachMembershipListReadsItsOwnRow() {
    assertEquals(SpaceMembershipStatus.MEMBER, EntityBuilder.toMembershipStatus("member"));
    assertEquals(SpaceMembershipStatus.MANAGER, EntityBuilder.toMembershipStatus("manager"));
    assertEquals(SpaceMembershipStatus.PUBLISHER, EntityBuilder.toMembershipStatus("publisher"));
    assertEquals(SpaceMembershipStatus.REDACTOR, EntityBuilder.toMembershipStatus("redactor"));
    assertEquals(SpaceMembershipStatus.INVITED, EntityBuilder.toMembershipStatus("invited"));
    assertEquals(SpaceMembershipStatus.PENDING, EntityBuilder.toMembershipStatus("PENDING"));
    assertEquals(SpaceMembershipStatus.IGNORED, EntityBuilder.toMembershipStatus("ignored"));
    assertEquals(SpaceMembershipStatus.MEMBER, EntityBuilder.toMembershipStatus("disabled"));
    assertEquals(SpaceMembershipStatus.MEMBER, EntityBuilder.toMembershipStatus("unknown"));
    assertEquals(SpaceMembershipStatus.MEMBER, EntityBuilder.toMembershipStatus(null));
  }
}
