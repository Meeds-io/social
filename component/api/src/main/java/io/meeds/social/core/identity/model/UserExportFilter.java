/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License; or (at your option) any later version.
 * This program is distributed in the hope that it will be useful;
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not; write to the Free Software Foundation;
 * Inc.; 51 Franklin Street; Fifth Floor; Boston; MA 02110-1301; USA.
 */
package io.meeds.social.core.identity.model;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserExportFilter {

  private String       query;

  private List<String> includeUsers;

  private boolean      searchEmail;

  /**
   * Whether the e-mail search matches every address, the hidden ones included:
   * set for an administrator only
   */
  private boolean      searchHiddenEmail;

  private boolean      searchUsername;

  private String       status;

  private String       userType;

  private String       isConnected;

  private List<Long>   spaceIds;

  private List<String> groupIds;

  private boolean      includeInheritedMemberships;

  private boolean      isDisabled;

  private String       enrollmentStatus;

  private boolean      excludeCurrentUser;

  private String       sortField;

  private String       sortDirection;

}
