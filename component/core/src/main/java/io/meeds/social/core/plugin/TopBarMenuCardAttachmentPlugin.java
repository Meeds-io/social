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
package io.meeds.social.core.plugin;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.services.security.Identity;

/**
 * The image of a card shown in a submenu of a site's top bar navigation. Its
 * object id is {@code <site id>:<menu name>:<page name>}, and its rights are
 * the site's: who sees the site sees its cards, who edits the site edits them.
 * Layout writes these images, with the menu's preferences.
 */
@Component
public class TopBarMenuCardAttachmentPlugin extends SiteAttachmentPlugin {

  public static final String  OBJECT_TYPE = "topBarMenuCard";

  private static final String SEPARATOR   = ":";

  @Override
  public String getObjectType() {
    return OBJECT_TYPE;
  }

  @Override
  public boolean hasAccessPermission(Identity userIdentity, String objectId) throws ObjectNotFoundException {
    return super.hasAccessPermission(userIdentity, getSiteId(objectId));
  }

  @Override
  public boolean hasEditPermission(Identity userIdentity, String objectId) throws ObjectNotFoundException {
    return super.hasEditPermission(userIdentity, getSiteId(objectId));
  }

  @Override
  public long getAudienceId(String objectId) throws ObjectNotFoundException {
    return super.getAudienceId(getSiteId(objectId));
  }

  @Override
  public long getSpaceId(String objectId) throws ObjectNotFoundException {
    return super.getSpaceId(getSiteId(objectId));
  }

  /**
   * Only the image of a site online and open to everyone: never a draft's,
   * whose image is not published yet, nor a user site's or a template's
   */
  @Override
  public boolean isPublic(String objectId) {
    String siteId = StringUtils.substringBefore(objectId, SEPARATOR);
    PortalConfig site = StringUtils.isNumeric(siteId) ? layoutService.getPortalConfig(Long.parseLong(siteId)) : null;
    return site != null
           && StringUtils.equalsAnyIgnoreCase(site.getType(), PortalConfig.PORTAL_TYPE, PortalConfig.GROUP_TYPE)
           && ArrayUtils.contains(site.getAccessPermissions(), UserACL.EVERYONE);
  }

  private static String getSiteId(String objectId) throws ObjectNotFoundException {
    String siteId = StringUtils.substringBefore(objectId, SEPARATOR);
    if (!StringUtils.isNumeric(siteId) || StringUtils.countMatches(objectId, SEPARATOR) < 2) {
      throw new ObjectNotFoundException(String.format("Card '%s' of a top bar navigation isn't found", objectId));
    }
    return siteId;
  }

}
