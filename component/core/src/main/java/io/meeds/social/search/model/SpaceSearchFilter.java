/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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

import io.meeds.social.space.constant.SpaceMembershipStatus;
import io.meeds.social.space.constant.SpaceRegistration;
import io.meeds.social.space.constant.SpaceVisibility;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

@AllArgsConstructor
@EqualsAndHashCode
@Data
public class SpaceSearchFilter {

  private String                username;

  private long                  userIdentityId;

  private List<Long>            templateIds;

  private List<Long>            managingTemplateIds;

  private List<Long>            categoryIds;

  private List<Long>            excludedCategoryIds;

  private String                term;

  private boolean               favorites;

  private List<String>          tagNames;

  private SpaceMembershipStatus status;

  private SpaceRegistration     registration;

  private SpaceVisibility       visibility;

  private String                sortField;

  private String                sortDirection;

  /**
   * The ids of the spaces a search contributor found by their form values,
   * added to the term clause, inside the permission filters; empty for none.
   */
  private List<String>          contributedIds = List.of();

  /**
   * A filter with no contributed ids.
   *
   * @param username the viewer's username
   * @param userIdentityId the viewer's identity id
   * @param templateIds the space templates kept, null for all
   * @param managingTemplateIds the space templates the viewer manages
   * @param categoryIds the categories kept, null for all
   * @param excludedCategoryIds the categories left out
   * @param term the name condition
   * @param favorites whether only the viewer's favorite spaces are kept
   * @param tagNames the tags, any of which a space must carry
   * @param status the viewer's membership status kept, null for any
   * @param registration the registration kept, null for any
   * @param visibility the visibility kept, null for any
   * @param sortField the sort field
   * @param sortDirection the sort direction
   */
  public SpaceSearchFilter(String username, // NOSONAR
                           long userIdentityId,
                           List<Long> templateIds,
                           List<Long> managingTemplateIds,
                           List<Long> categoryIds,
                           List<Long> excludedCategoryIds,
                           String term,
                           boolean favorites,
                           List<String> tagNames,
                           SpaceMembershipStatus status,
                           SpaceRegistration registration,
                           SpaceVisibility visibility,
                           String sortField,
                           String sortDirection) {
    this(username,
         userIdentityId,
         templateIds,
         managingTemplateIds,
         categoryIds,
         excludedCategoryIds,
         term,
         favorites,
         tagNames,
         status,
         registration,
         visibility,
         sortField,
         sortDirection,
         List.of());
  }

}
