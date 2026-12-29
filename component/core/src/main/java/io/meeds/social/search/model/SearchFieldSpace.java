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
package io.meeds.social.search.model;

import java.util.List;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

/**
 * A space the Search field is limited to, as shown to one of its members
 */
public record SearchFieldSpace(String id, String prettyName, String displayName) {

  /**
   * @param spaceIds spaces selected in the settings
   * @param spaceService {@link SpaceService}
   * @param username current user, blank for a visitor
   * @return the selected spaces the user is a member of: the name of another
   *         one is never sent to the page
   */
  public static List<SearchFieldSpace> getMemberSpaces(List<Long> spaceIds, SpaceService spaceService, String username) {
    if (StringUtils.isBlank(username)) {
      return List.of();
    }
    return spaceIds.stream()
                   .map(spaceService::getSpaceById)
                   .filter(Objects::nonNull)
                   .filter(space -> spaceService.isMember(space, username))
                   .map(SearchFieldSpace::toSearchFieldSpace)
                   .toList();
  }

  /**
   * @param spaceIds spaces selected in the settings
   * @param spaceService {@link SpaceService}
   * @param username current user, blank for a visitor
   * @return the ids of the selected spaces the user is a member of
   */
  public static List<Long> getMemberSpaceIds(List<Long> spaceIds, SpaceService spaceService, String username) {
    return getMemberSpaces(spaceIds, spaceService, username).stream().map(space -> Long.valueOf(space.id())).toList();
  }

  /**
   * @param spaceIds spaces selected in the settings
   * @param spaceService {@link SpaceService}
   * @param username current user, blank for a visitor
   * @return the ids of the selected spaces that still exist and the user is
   *         not a member of, in their order: a deleted space is none of them
   */
  public static List<Long> getOtherSpaceIds(List<Long> spaceIds, SpaceService spaceService, String username) {
    return spaceIds.stream()
                   .filter(id -> {
                     Space space = spaceService.getSpaceById(id);
                     return space != null && (StringUtils.isBlank(username) || !spaceService.isMember(space, username));
                   })
                   .toList();
  }

  private static SearchFieldSpace toSearchFieldSpace(Space space) {
    return new SearchFieldSpace(space.getId(), space.getPrettyName(), space.getDisplayName());
  }

}
