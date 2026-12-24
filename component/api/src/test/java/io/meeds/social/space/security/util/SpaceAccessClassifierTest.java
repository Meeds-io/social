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
package io.meeds.social.space.security.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.Test;

public class SpaceAccessClassifierTest {

  private static final String         SPACE_GROUP = "/spaces/team";

  private final SpaceAccessClassifier classifier  = new SpaceAccessClassifier(SPACE_GROUP,
                                                                              Set.of("mary", "john")::contains,
                                                                              Set.of("*:/platform/administrators",
                                                                                     "*:/spaces/team"));

  @Test
  public void aMembershipOfTheSpaceGroupIsInside() {
    for (String identity : List.of("*:/spaces/team",
                                   "manager:/spaces/team",
                                   "member:/spaces/team",
                                   "redactor:/spaces/team",
                                   "publisher:/spaces/team")) {
      assertFalse(identity, classifier.isOutside(identity));
    }
  }

  @Test
  public void anotherMembershipIsOutside() {
    for (String identity : List.of("validator:/spaces/team",
                                   "*:/spaces/other",
                                   "manager:/spaces/team2",
                                   "*:/platform/users",
                                   "manager:/spaces")) {
      assertTrue(identity, classifier.isOutside(identity));
    }
  }

  @Test
  public void everyoneIsOutside() {
    assertTrue(classifier.isOutside("any"));
  }

  @Test
  public void theMembersAreInsideAndAnotherUserIsOutside() {
    assertFalse(classifier.isOutside("mary"));
    assertTrue(classifier.isOutside("paul"));
  }

  /**
   * The document's owner is no entry of its own: an entry naming a former
   * member who created the document is outside, one naming a member who
   * created it is inside as a member.
   */
  @Test
  public void theOwnerIsInsideOnlyAsAMember() {
    assertTrue(classifier.isOutside("formerMember"));
    assertTrue(classifier.hasOutsideEntry(List.of("manager:/spaces/team", "formerMember")));
    assertFalse(classifier.isOutside("john"));
    assertFalse(classifier.hasOutsideEntry(List.of("manager:/spaces/team", "john")));
  }

  @Test
  public void anIdentityOfTheDriveRootAccessListIsInside() {
    assertFalse(classifier.isOutside("*:/platform/administrators"));

    SpaceAccessClassifier withoutDriveRoot = new SpaceAccessClassifier(SPACE_GROUP, Set.of("mary")::contains, null);
    assertTrue(withoutDriveRoot.isOutside("*:/platform/administrators"));
  }

  @Test
  public void anAccessListWithOneOutsideEntryIsSharedOutside() {
    assertFalse(classifier.hasOutsideEntry(List.of("manager:/spaces/team", "john", "mary", "mary")));
    assertTrue(classifier.hasOutsideEntry(List.of("manager:/spaces/team", "john", "paul")));
    assertTrue(classifier.hasOutsideEntry(List.of("any", "john")));
    assertFalse(classifier.hasOutsideEntry(List.of()));
    assertFalse(classifier.hasOutsideEntry(null));
  }

}
