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

import java.util.Collection;
import java.util.Set;
import java.util.function.Predicate;

import org.apache.commons.lang3.StringUtils;

/**
 * Decides whether an entry of a space document's stored access list reaches
 * outside the space. An entry is inside when it is a membership of the space's
 * own group (*, manager, member, redactor, publisher), a member of the space,
 * or an identity present on the access list of the space's drive root; every
 * other entry, everyone ({@code any}) included, is outside. The document's
 * owner is no entry of its own: an entry naming the owner is inside only as one
 * of those, so a former member who created the document is outside. The caller
 * decides where membership is read from: the cached space for a listing, the
 * committed rows for a refusal, a removal or a grant.
 */
public class SpaceAccessClassifier {

  /** The membership types of the space's own group an entry may hold inside */
  public static final Set<String> SPACE_MEMBERSHIP_TYPES = Set.of("*", "manager", "member", "redactor", "publisher");

  private final String            spaceGroupId;

  private final Predicate<String> isMember;

  private final Set<String>       driveRootIdentities;

  /**
   * @param spaceGroupId the space's group, such as {@code /spaces/team}
   * @param isMember tells whether a user is a member of the space
   * @param driveRootIdentities the identities of the access list of the
   *          space's drive root
   */
  public SpaceAccessClassifier(String spaceGroupId, Predicate<String> isMember, Set<String> driveRootIdentities) {
    this.spaceGroupId = spaceGroupId;
    this.isMember = isMember;
    this.driveRootIdentities = driveRootIdentities == null ? Set.of() : Set.copyOf(driveRootIdentities);
  }

  /**
   * @param identities the identities of a document's access list, one per
   *          entry, repeated when an identity holds several permissions
   * @return true when at least one entry reaches outside the space
   */
  public boolean hasOutsideEntry(Collection<String> identities) {
    return identities != null && identities.stream().anyMatch(this::isOutside);
  }

  /**
   * @param identity the identity of an access entry: a user name, a
   *          membership such as {@code manager:/spaces/team}, or {@code any}
   * @return true when the entry reaches outside the space
   */
  public boolean isOutside(String identity) {
    if (StringUtils.isBlank(identity) || driveRootIdentities.contains(identity)) {
      return false;
    }
    int membershipSeparator = identity.indexOf(':');
    if (membershipSeparator > 0) {
      String membershipType = identity.substring(0, membershipSeparator);
      String groupId = identity.substring(membershipSeparator + 1);
      return !(StringUtils.equals(spaceGroupId, groupId) && SPACE_MEMBERSHIP_TYPES.contains(membershipType));
    }
    return !isMember.test(identity);
  }

}
