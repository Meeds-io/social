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
package io.meeds.social.cms.storage;

import java.util.List;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataKey;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.storage.model.CMSSettingMetadataObject;

public class CMSStorage {

  /** The metadata type {@link CMSSetting}s are persisted under. */
  public static final String METADATA_TYPE = "CMSSetting";

  /** Backing generic metadata store {@link CMSSetting}s are persisted through. */
  private MetadataService    metadataService;

  public CMSStorage(MetadataService metadataService) {
    this.metadataService = metadataService;
  }

  public CMSSetting getSetting(String type, String name) {
    List<MetadataItem> metadataItems = metadataService.getMetadataItemsByMetadataTypeAndObject(METADATA_TYPE,
                                                                                               new CMSSettingMetadataObject(type,
                                                                                                                            name));
    return metadataItems.stream()
                        .map(item -> new CMSSetting(type, name, item.getMetadata().getName(), item.getSpaceId()))
                        .findFirst()
                        .orElse(null);
  }

  public List<CMSSetting> getSettingsByType(String type) {
    List<MetadataItem> metadataItems = metadataService.getMetadataItemsByMetadataTypeAndObjectType(METADATA_TYPE, type);
    return metadataItems.stream()
                        .map(item -> new CMSSetting(type, item.getObjectId(), item.getMetadata().getName(), item.getSpaceId()))
                        .toList();
  }

  public List<CMSSetting> getSettingsByTypeAndPageReference(String type, String pageReference) {
    List<MetadataItem> metadataItems = metadataService.getMetadataItemsByMetadataNameAndTypeAndObject(pageReference,
                                                                                                       METADATA_TYPE,
                                                                                                       type,
                                                                                                       0,
                                                                                                       -1);
    return metadataItems.stream()
                        .map(item -> new CMSSetting(type, item.getObjectId(), pageReference, item.getSpaceId()))
                        .toList();
  }

  public void saveSetting(String type,
                          String name,
                          String pageReference,
                          long spaceId,
                          long userCreatorId) throws ObjectAlreadyExistsException {
    CMSSettingMetadataObject cmsSettingObject = new CMSSettingMetadataObject(type, name, spaceId);
    MetadataKey metadataKey = new MetadataKey(METADATA_TYPE,
                                              pageReference,
                                              spaceId);
    metadataService.createMetadataItem(cmsSettingObject,
                                       metadataKey,
                                       userCreatorId);
  }

  public void deleteSetting(String type, String name) {
    metadataService.deleteMetadataItemsByMetadataTypeAndObject(METADATA_TYPE, new CMSSettingMetadataObject(type, name));
  }

}
