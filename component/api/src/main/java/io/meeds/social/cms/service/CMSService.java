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

import java.util.List;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.space.model.Space;

import io.meeds.social.cms.model.CMSSetting;

public interface CMSService {

  /**
   * Checks whether the user has access permission or not to an application
   * content referenced inside a page using {@link PageKey} and using
   * {@link Space} identifier. If the user has access to the page or is member
   * of the designated space (if id > 0), then this will return true, else
   * return false.
   * 
   * @param identity {@link Identity} user ACL identity to check
   * @param pageReference {@link PageKey#format()} of format TYPE::OWNER::NAME
   * @param spaceId {@link Space#getId()} technical identifier
   * @return true if has access else false
   */
  boolean hasAccessPermission(Identity identity, String pageReference, long spaceId);

  /**
   * Checks whether the user has access permission or not to an application
   * content referenced using its setting type and name in order to retrieve its
   * page reference and corresponding {@link Space} identifier. If the user has
   * access to the page or is member of the designated space (if id > 0), then
   * this will return true, else return false.
   * 
   * @param identity {@link Identity} user ACL identity to check
   * @param settingType Setting content type (notes, attachment, links...)
   * @param settingName Setting content name
   * @return true if has access else false
   */
  boolean hasAccessPermission(Identity identity, String settingType, String settingName);

  /**
   * Checks whether the user has edit permission or not to an application
   * content referenced using its setting type and name in order to retrieve its
   * {@link PageKey} and using {@link Space} identifier. If the user has edit
   * permission to the page (member of /platform/administrators or
   * publisher:/platform/web-contibutors) or is manager|publisher of the
   * designated space (if id > 0), then this will return true, else return
   * false.
   * 
   * @param identity {@link Identity} user ACL identity to check
   * @param pageReference {@link PageKey#format()} of format TYPE::OWNER::NAME
   * @param spaceId {@link Space#getId()} technical identifier
   * @return true if has edit access else false
   */
  boolean hasEditPermission(Identity identity, String pageReference, long spaceId);

  /**
   * Checks whether the user may edit one application content, named with the
   * page reference and the space its setting records. On a site whose pages a
   * page-rights plugin answers, the page does not tell one of its contents
   * from another: the plugin's content answer for that type and name is the
   * answer, alone. On every other site this is
   * {@link #hasEditPermission(Identity, String, long)}.
   * 
   * @param identity {@link Identity} user ACL identity to check
   * @param pageReference {@link PageKey#format()} the setting is recorded
   *          under
   * @param spaceId {@link Space#getId()} the setting is recorded with
   * @param settingType Setting content type
   * @param settingName Setting content name
   * @return true if has edit access else false
   */
  boolean hasEditPermission(Identity identity, String pageReference, long spaceId, String settingType, String settingName);

  /**
   * Checks whether the user has edit permission or not to an application
   * content referenced inside a page using {@link PageKey} and using
   * {@link Space} identifier. If the user has edit permission to the page
   * (member of /platform/administrators or publisher:/platform/web-contibutors)
   * or is manager|publisher of the designated space (if id > 0), then this will
   * return true, else return false.
   * 
   * @param identity {@link Identity} user ACL identity to check
   * @param settingType Setting content type (notes, attachment, links...)
   * @param settingName Setting content name
   * @return true if has edit access else false
   */
  boolean hasEditPermission(Identity identity, String settingType, String settingName);

  /**
   * Saves the Page reference and corresponding space identifier to the setting
   * content type and name.
   *
   * @param settingType Setting content type (notes, attachment, links...)
   * @param settingName Setting content name
   * @param pageReference {@link PageKey#format()} of format TYPE::OWNER::NAME
   * @param spaceId {@link Space#getId()} technical identifier
   * @param userCreatorId identifier of the identity that created the setting
   * @throws ObjectAlreadyExistsException when the setting already exists
   */
  void saveSettingName(String settingType,
                       String settingName,
                       String pageReference,
                       long spaceId,
                       long userCreatorId) throws ObjectAlreadyExistsException;

  /**
   * Deletes a setting: its record only. The application that keys a content
   * on the setting deletes that content first, and the setting last.
   * 
   * @param identity {@link Identity} of the user deleting it
   * @param settingType Setting content type
   * @param settingName Setting content name
   * @throws ObjectNotFoundException when no setting has that type and name
   * @throws IllegalAccessException when the user may not edit the setting
   */
  void deleteSetting(Identity identity,
                     String settingType,
                     String settingName) throws ObjectNotFoundException, IllegalAccessException;

  /**
   * @param settingType Setting content type (notes, attachment, links...)
   * @param settingName Setting content name
   * @return true is setting name for corresponding type exists, else false
   */
  boolean isSettingNameExists(String settingType, String settingName);

  /**
   * @param settingType Setting content type (notes, attachment, links...)
   * @param settingName Setting content name
   * @return {@link CMSSetting} if exists elase null
   */
  CMSSetting getSetting(String settingType, String settingName);

  /**
   * @param settingType Setting content type (notes, attachment, links...)
   * @return all {@link CMSSetting} registered for the given content type
   */
  List<CMSSetting> getSettingsByType(String settingType);

  /**
   * Retrieves only the {@link CMSSetting}s of the given content type bound
   * to the given page — unlike {@link #getSettingsByType}, this doesn't scan
   * every setting of the content type, since the page reference is itself
   * the metadata name settings are indexed by.
   *
   * @param settingType Setting content type (notes, attachment, links...)
   * @param pageReference {@link PageKey#format()} of format TYPE::OWNER::NAME
   * @return the {@link CMSSetting}s of the given content type bound to the given page
   */
  List<CMSSetting> getSettingsByTypeAndPageReference(String settingType, String pageReference);

}
