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
package org.exoplatform.social.core.profileproperty;

import java.util.List;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.container.component.ComponentPlugin;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;

public interface ProfilePropertyService {
  String LABELS_OBJECT_TYPE = "profileProperty";

  /**
   * Retrive the list of all {@link ProfilePropertySetting} objects
   *
   * @return {@link List} of {@link ProfilePropertySetting}
   */
  List<ProfilePropertySetting> getPropertySettings();

  /**
   * Retrive the list of synchronized {@link ProfilePropertySetting} objects
   *
   * @return {@link List} of {@link ProfilePropertySetting}
   */
  List<ProfilePropertySetting> getSynchronizedPropertySettings();

  /**
   * Retrieves the ProfileProperty item with given
   * {@link ProfilePropertySetting} propertyName
   *
   * @return {@link ProfilePropertySetting} if exist or null if not
   */
  ProfilePropertySetting getProfileSettingById(Long id);

  /**
   * Retrieves the ProfileProperty item with given
   * {@link ProfilePropertySetting} propertyName
   *
   * @return {@link ProfilePropertySetting} if exist or null if not
   */
  ProfilePropertySetting getProfileSettingByName(String name);

  /**
   * Creates a new {@link ProfilePropertySetting} object
   *
   * @param profilePropertySetting {@link ProfilePropertySetting}
   * @return newly created {@link ProfilePropertySetting}
   */
  ProfilePropertySetting createPropertySetting(ProfilePropertySetting profilePropertySetting) throws ObjectAlreadyExistsException;

  /**
   * Updates the given {@link ProfilePropertySetting} object
   *
   * @param profilePropertySetting {@link ProfilePropertySetting}
   */
  void updatePropertySetting(ProfilePropertySetting profilePropertySetting);

  /**
   * Deletes the {@link ProfilePropertySetting} object with given Id
   *
   * @param id {@link Long}
   */
  void deleteProfilePropertySetting(Long id);

  /**
   * Checks if the given {@link ProfilePropertySetting} object can be
   * synchronized with a group
   * 
   * @param id {@link ProfilePropertySetting} identifier
   * @return {@link Boolean}
   */
  boolean isGroupSynchronizedEnabledProperty(Long id);

  /**
   * Retreive the list {@link List} of {@link String} of property settings names
   *
   * @return {@link List} of {@link String}
   */
  List<String> getPropertySettingNames();

  void addProfilePropertyPlugin(ComponentPlugin profilePropertyInitPlugin);

  /**
   * Checks if the current property is a default property
   * 
   * @param propertySetting
   * @return Boolean : true if the current property is a default property
   */
  boolean isDefaultProperties(ProfilePropertySetting propertySetting);

  /**
   * Gets unhiddenable properties
   *
   * @return {@link List} of {@link String}
   */
  List<String> getUnhiddenableProfileProperties();

  /**
   * Gets excluded quick search properties
   *
   * @return {@link List} of {@link String}
   */
  List<String> getExcludedQuickSearchProperties();

  /**
   * Checks if property is hiddenable
   *
   * @param id {@link ProfilePropertySetting} identifier
   * @return true if property is hiddenbale and false otherwise
   */
  boolean isPropertySettingHiddenable(Long id);

  /**
   * Hide profile property setting
   *
   * @param userIdentityId user identity id
   * @param profilePropertyId profile property id
   */
  void hidePropertySetting(long userIdentityId, long profilePropertyId);

  /**
   * Show profile property setting
   *
   * @param userIdentityId user identity id
   * @param profilePropertyId profile property id
   */
  void showPropertySetting(long userIdentityId, long profilePropertyId);

  /**
   * Get hidden profile property Ids
   *
   * @param userIdentityId user identity ide
   * @return {@link List} of {@link Long}
   */
  List<Long> getHiddenProfilePropertyIds(long userIdentityId);

  /**
   * Tells whether a profile property of a user is shown to a viewer who is
   * neither that user nor an administrator: its setting exists and is visible,
   * the user did not hide it and, for the e-mail property, the setting is
   * active as well. A sub-field also follows its parent property, which has to
   * be visible and not hidden. The user and the administrators are not held to
   * this rule: the caller grants them the value. An answer that every reader gets
   * alike (a shared text, an index, a document) holds all of them to it.
   * <p>
   * It reads the user's hidden properties at each call: a caller that checks
   * several properties of one profile reads them once with
   * {@link #getHiddenProfilePropertyIds(long)} instead.
   *
   * @param ownerIdentityId identity id of the user owning the property
   * @param propertyName name of the profile property
   * @return true when the value may be given to such a viewer; false when it
   *         may not, and when no property setting has that name, the caller
   *         deciding what to answer then
   */
  boolean isPropertyShown(long ownerIdentityId, String propertyName);

  /**
   * Queues the reindexing of every user holding a value for a profile
   * property, after an edit that changes the string the profile index holds
   * for its values (a dropdown option's value or labels, a removed option, the
   * dropdown switch). The holders are read from the database in pages, on a
   * single thread of the service, one walk at a time; the method returns at
   * once.
   *
   * @param propertyName the name of the profile property
   */
  void reindexPropertyHolders(String propertyName);

  /**
   * Gets excluded analytics index properties
   *
   * @return {@link List} of {@link String}
   */
  List<String> getExcludedAnalyticsIndexProperties();

  /**
   * Check if the property name appears in the first,
   * second or third field of the profile card
   *
   * @param propertyName property name
   */
  boolean isUserCardFieldSettings(String propertyName);
}