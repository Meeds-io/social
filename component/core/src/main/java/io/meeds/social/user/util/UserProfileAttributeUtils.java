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
package io.meeds.social.user.util;

import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.UserProfile;
import org.exoplatform.services.organization.UserProfileHandler;
import org.exoplatform.services.organization.idm.UserProfileAttributeWriter;

public class UserProfileAttributeUtils {

  private UserProfileAttributeUtils() {
    // Utility class
  }

  /**
   * Writes one attribute of a user profile alone where the store can: a
   * profile save writes back every attribute as it was read, over what another
   * request changed meanwhile
   *
   * @param  organizationService the organization service
   * @param  username            the user whose profile is written
   * @param  name                the attribute name
   * @param  value               the attribute value
   * @throws Exception           when the store refuses the write
   */
  public static void saveAttribute(OrganizationService organizationService,
                                   String username,
                                   String name,
                                   String value) throws Exception { // NOSONAR the store's own contract
    UserProfileHandler profileHandler = organizationService.getUserProfileHandler();
    if (profileHandler instanceof UserProfileAttributeWriter attributeWriter) {
      attributeWriter.saveAttribute(username, name, value);
      return;
    }
    UserProfile profile = profileHandler.findUserProfileByName(username);
    if (profile == null) {
      profile = profileHandler.createUserProfileInstance(username);
    }
    profile.setAttribute(name, value);
    profileHandler.saveUserProfile(profile, true);
  }

}
