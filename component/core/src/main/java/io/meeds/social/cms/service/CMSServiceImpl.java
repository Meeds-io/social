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
package io.meeds.social.cms.service;

import java.util.Arrays;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.storage.CMSStorage;

public class CMSServiceImpl implements CMSService {

  /** Class-level logger. */
  private static final Log LOG = ExoLogger.getLogger(CMSServiceImpl.class);

  /** Used to resolve the page a setting is bound to. */
  private LayoutService    layoutService;

  /** Used to resolve the space a setting's page belongs to. */
  private SpaceService     spaceService;

  /** Persists and retrieves {@link CMSSetting}s. */
  private CMSStorage       cmsStorage;

  /** Used to check edit access on a setting's page. */
  private UserACL          userACL;

  public CMSServiceImpl(LayoutService layoutService,
                        SpaceService spaceService,
                        CMSStorage cmsStorage,
                        UserACL userACL) {
    this.layoutService = layoutService;
    this.spaceService = spaceService;
    this.cmsStorage = cmsStorage;
    this.userACL = userACL;
  }

  @Override
  public CMSSetting getSetting(String type, String name) {
    return cmsStorage.getSetting(type, name);
  }

  @Override
  public List<CMSSetting> getSettingsByType(String type) {
    return cmsStorage.getSettingsByType(type);
  }

  @Override
  public List<CMSSetting> getSettingsByTypeAndPageReference(String type, String pageReference) {
    return cmsStorage.getSettingsByTypeAndPageReference(type, pageReference);
  }

  @Override
  public boolean hasAccessPermission(Identity identity, String type, String name) {
    CMSSetting setting = getSetting(type, name);
    return setting == null ? isContentManager(identity) :
                           hasAccessPermission(identity, setting.getPageReference(), setting.getSpaceId());
  }

  @Override
  public boolean hasAccessPermission(Identity identity, String pageReference, long spaceId) {
    PageKey claimedPage = getClaimedSitePage(pageReference);
    if (claimedPage != null) {
      // A plugin answers who views the site's pages: neither their
      // expressions, nor the content managers, nor the space
      return userACL.hasAccessPermission(toPage(claimedPage), identity);
    }
    String[] accessPermissions = getAccessPermissions(pageReference);
    return (accessPermissions != null && accessPermissions.length > 0
            && StringUtils.equals(UserACL.EVERYONE, accessPermissions[0]))
           || (identity != null && Arrays.stream(accessPermissions).anyMatch(perm -> userACL.hasPermission(identity, perm)))
           || hasEditPermission(identity, pageReference, spaceId);
  }

  @Override
  public boolean hasEditPermission(Identity identity, String type, String name) {
    CMSSetting setting = getSetting(type, name);
    return setting == null ? isContentManager(identity) :
                           hasEditPermission(identity, setting.getPageReference(), setting.getSpaceId(), type, name);
  }

  @Override
  public boolean hasEditPermission(Identity identity, String pageReference, long spaceId, String type, String name) {
    PageKey claimedPage = getClaimedSitePage(pageReference);
    if (claimedPage != null) {
      // The plugin's content answer alone, administrators and content
      // managers included
      return !isAnonymous(identity) && userACL.hasContentEditPermission(claimedPage, type, name, identity);
    }
    return hasEditPermission(identity, pageReference, spaceId);
  }

  @Override
  public boolean hasEditPermission(Identity identity, String pageReference, long spaceId) {
    if (isAnonymous(identity)) {
      return false;
    }
    PageKey claimedPage = getClaimedSitePage(pageReference);
    if (claimedPage != null) {
      // This form names no content: on a claimed site it follows the page's
      // own write, which the plugin answers for administrators too
      return userACL.hasWritePermission(toPage(claimedPage), identity);
    }
    String editPermission = getEditPermission(pageReference);
    boolean hasEditPermission = isContentManager(identity) || (editPermission != null && userACL.hasPermission(identity, editPermission));
    if (hasEditPermission || spaceId <= 0) {
      return hasEditPermission;
    } else {
      Space space = spaceService.getSpaceById(String.valueOf(spaceId));
      return spaceService.canPublishOnSpace(space, identity.getUserId());
    }
  }

  @Override
  public void saveSettingName(String type,
                              String name,
                              String pageReference,
                              long spaceId,
                              long userCreatorId) throws org.exoplatform.commons.ObjectAlreadyExistsException {
    if (StringUtils.isBlank(pageReference)) {
      throw new IllegalArgumentException("pageReference is mandatory");
    }
    if (StringUtils.isBlank(type)) {
      throw new IllegalArgumentException("contentType is mandatory");
    }
    if (StringUtils.isBlank(name)) {
      throw new IllegalArgumentException("name is mandatory");
    }
    cmsStorage.saveSetting(type, name, pageReference, spaceId, userCreatorId);
  }

  @Override
  public void deleteSetting(Identity identity, String type, String name) throws ObjectNotFoundException, IllegalAccessException {
    if (getSetting(type, name) == null) {
      throw new ObjectNotFoundException(String.format("Setting %s of type %s doesn't exist", name, type));
    } else if (identity == null || !hasEditPermission(identity, type, name)) {
      throw new IllegalAccessException(String.format("Setting %s of type %s isn't editable by the user", name, type));
    }
    cmsStorage.deleteSetting(type, name);
  }

  @Override
  public boolean isSettingNameExists(String type, String name) {
    return getSetting(type, name) != null;
  }

  private boolean isAnonymous(Identity identity) {
    return identity == null || StringUtils.equals(identity.getUserId(), IdentityConstants.ANONIM);
  }

  /**
   * @return the page the reference names when a page-rights plugin answers
   *         the page checks of its site, else null. It is read from the
   *         reference alone: a claimed site's page takes none of its stored
   *         permissions.
   */
  private PageKey getClaimedSitePage(String pageReference) {
    if (StringUtils.isBlank(pageReference)) {
      return null;
    }
    PageKey pageKey;
    try {
      pageKey = PageKey.parse(pageReference);
    } catch (IllegalArgumentException e) {
      // A reference naming no page (a shared layout's) is no claimed site's
      return null;
    }
    return userACL.isClaimedSite(pageKey.getSite().getTypeName(), pageKey.getSite().getName()) ? pageKey : null;
  }

  private Page toPage(PageKey pageKey) {
    return new Page(pageKey.getSite().getTypeName(), pageKey.getSite().getName(), pageKey.getName());
  }

  private boolean isContentManager(Identity identity) {
    return identity.isMemberOf(userACL.getAdminGroups())
           || identity.isMemberOf(SpaceUtils.PLATFORM_PUBLISHER_GROUP, SpaceUtils.PUBLISHER);
  }

  private String[] getAccessPermissions(String pageReference) {
    Page page = layoutService.getPage(pageReference);
    return page == null ? new String[0] : page.getAccessPermissions();
  }

  private String getEditPermission(String pageReference) {
    try {
      Page page = layoutService.getPage(pageReference);
      return page == null ? null : page.getEditPermission();
    } catch (Exception e) {
      LOG.warn("Error while getting page with reference {}", pageReference, e);
      return null;
    }
  }

}
