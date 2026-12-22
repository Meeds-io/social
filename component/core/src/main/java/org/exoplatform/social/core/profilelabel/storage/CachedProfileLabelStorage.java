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
package org.exoplatform.social.core.profilelabel.storage;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import org.exoplatform.commons.cache.future.FutureExoCache;
import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.social.core.jpa.storage.dao.jpa.ProfileLabelDAO;
import org.exoplatform.social.core.jpa.storage.entity.ProfileLabelEntity;
import org.exoplatform.social.core.model.ProfileLabel;
import org.exoplatform.social.core.profilelabel.model.ProfileLabelKey;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.storage.ProfileSettingStorage;

import io.meeds.common.TransactionCallbacks;

/**
 * Caches the labels of each existing profile property, an empty list included.
 * Object types and ids come from requests: only the labels of an existing profile
 * property, designated by its canonical id, are cached, so that a request can't
 * fill the cache. A write evicts each key it changes after the write, and again
 * once the transaction completes, when one is active: a reader can cache the
 * former labels in between.
 */
public class CachedProfileLabelStorage extends ProfileLabelStorage {

  public static final String                                  PROFILE_LABELS_CACHE_NAME = "social.profileLabels";

  private final ProfileLabelDAO                               profileLabelDAO;

  private final FutureExoCache<ProfileLabelKey, List<ProfileLabel>, AtomicReference<List<ProfileLabel>>> futureCache;

  public CachedProfileLabelStorage(CacheService cacheService,
                                   ProfileLabelDAO labelDAO,
                                   ProfileSettingStorage profileSettingStorage) {
    super(labelDAO);
    profileLabelDAO = labelDAO;
    ExoCache<ProfileLabelKey, List<ProfileLabel>> cache = cacheService.getCacheInstance(PROFILE_LABELS_CACHE_NAME);
    futureCache = new FutureExoCache<>((loaded, key) -> {
      List<ProfileLabel> labels = super.findLabelByObjectTypeAndObjectId(key.objectType(), key.objectId());
      loaded.set(labels);
      // A null result isn't cached
      return profileSettingStorage.getProfileSettingById(Long.valueOf(key.objectId())) == null ? null : labels;
    }, cache);
  }

  @Override
  public List<ProfileLabel> findLabelByObjectTypeAndObjectId(String objectType, String objectId) {
    if (!isCacheable(objectType, objectId)) {
      return super.findLabelByObjectTypeAndObjectId(objectType, objectId);
    }
    AtomicReference<List<ProfileLabel>> loaded = new AtomicReference<>();
    List<ProfileLabel> labels = futureCache.get(loaded, new ProfileLabelKey(objectType, objectId));
    if (labels == null) {
      labels = loaded.get() == null ? super.findLabelByObjectTypeAndObjectId(objectType, objectId) : loaded.get();
    }
    return labels.stream().map(this::copy).toList();
  }

  @Override
  public ProfileLabel saveLabel(ProfileLabel profileLabel, boolean isNew) {
    Set<ProfileLabelKey> keys = new LinkedHashSet<>();
    if (profileLabel != null) {
      addKey(keys, profileLabel.getObjectType(), profileLabel.getObjectId());
      if (!isNew && profileLabel.getId() != null) {
        addStoredKey(keys, profileLabel.getId());
      }
    }
    try {
      return super.saveLabel(profileLabel, isNew);
    } finally {
      invalidate(keys);
    }
  }

  @Override
  public void deleteLabel(Long id) {
    Set<ProfileLabelKey> keys = new LinkedHashSet<>();
    addStoredKey(keys, id);
    try {
      super.deleteLabel(id);
    } finally {
      invalidate(keys);
    }
  }

  private void addStoredKey(Set<ProfileLabelKey> keys, Long id) {
    ProfileLabelEntity storedLabel = profileLabelDAO.find(id);
    if (storedLabel != null) {
      addKey(keys, storedLabel.getObjectType(), storedLabel.getObjectId());
    }
  }

  /**
   * Adds the cached key a written label belongs to. A database may match the
   * object type regardless of its case and trailing spaces, so a written value
   * differing only by those evicts the canonical key.
   */
  private void addKey(Set<ProfileLabelKey> keys, String objectType, String objectId) {
    String type = StringUtils.stripEnd(objectType, " ");
    String id = StringUtils.stripEnd(objectId, " ");
    if (StringUtils.equalsIgnoreCase(type, ProfilePropertyService.LABELS_OBJECT_TYPE)
        && isCacheable(ProfilePropertyService.LABELS_OBJECT_TYPE, id)) {
      keys.add(new ProfileLabelKey(ProfilePropertyService.LABELS_OBJECT_TYPE, id));
    }
  }

  private boolean isCacheable(String objectType, String objectId) {
    if (!ProfilePropertyService.LABELS_OBJECT_TYPE.equals(objectType)) {
      return false;
    }
    long id = NumberUtils.toLong(objectId);
    return id > 0 && String.valueOf(id).equals(objectId);
  }

  private void invalidate(Set<ProfileLabelKey> keys) {
    evict(keys);
    TransactionCallbacks.afterCompletion(() -> evict(keys));
  }

  private void evict(Set<ProfileLabelKey> keys) {
    keys.forEach(key -> {
      futureCache.removeFuture(key);
      futureCache.remove(key);
    });
  }

  private ProfileLabel copy(ProfileLabel label) {
    return new ProfileLabel(label.getId(), label.getObjectId(), label.getObjectType(), label.getLabel(), label.getLanguage());
  }

}
