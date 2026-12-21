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
package io.meeds.social.cms.storage.cache;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.concurrent.ConcurrentFIFOExoCache;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataObject;

import io.meeds.common.TransactionCallbacks;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.storage.CMSStorage;

@SuppressWarnings({ "rawtypes", "unchecked" })
public class CachedCMSStorageTest {

  private static final String TYPE           = "testContentType";

  private static final String NAME           = "testSettingName";

  private static final String PAGE_REFERENCE = "testPage";

  private MetadataService     metadataService;

  private CachedCMSStorage    cmsStorage;

  private List<Runnable>      afterCommit = new ArrayList<>();

  private MockedStatic<TransactionCallbacks> transactionCallbacks;

  @Before
  public void setUp() {
    transactionCallbacks = mockStatic(TransactionCallbacks.class);
    transactionCallbacks.when(() -> TransactionCallbacks.afterCompletion(any())).thenAnswer(invocation -> {
      afterCommit.add(invocation.getArgument(0));
      return true;
    });
    metadataService = mock(MetadataService.class);
    when(metadataService.getMetadataItemsByMetadataTypeAndObject(eq(CMSStorage.METADATA_TYPE),
                                                                 any(MetadataObject.class))).thenReturn(Collections.emptyList());
    CacheService cacheService = mock(CacheService.class);
    when(cacheService.getCacheInstance(CachedCMSStorage.CACHE_NAME)).thenReturn(new ConcurrentFIFOExoCache<>(100));
    cmsStorage = new CachedCMSStorage(cacheService, metadataService);
  }

  @After
  public void tearDown() {
    transactionCallbacks.close();
  }

  @Test
  public void anAbsenceReadBeforeTheSaveCommitsIsEvictedOnceItCommits() throws Exception {
    cmsStorage.saveSetting(TYPE, NAME, PAGE_REFERENCE, 2L, 1L);
    // Another thread reads the setting before the save commits: no item yet
    assertNull(cmsStorage.getSetting(TYPE, NAME));

    stubSavedSetting();
    afterCommit.forEach(Runnable::run);

    assertNotNull(cmsStorage.getSetting(TYPE, NAME));
  }

  @Test
  public void anAbsenceLoadInFlightDuringTheSaveIsNotWrittenBack() throws Exception {
    CountDownLatch loaderBlocked = new CountDownLatch(1);
    CountDownLatch releaseLoader = new CountDownLatch(1);
    when(metadataService.getMetadataItemsByMetadataTypeAndObject(eq(CMSStorage.METADATA_TYPE),
                                                                 argThat(object -> isSettingObject(object, NAME)))).thenAnswer(invocation -> {
                                                                   // The load reads the database before the save commits
                                                                   loaderBlocked.countDown();
                                                                   releaseLoader.await(10, TimeUnit.SECONDS);
                                                                   return Collections.emptyList();
                                                                 });
    Thread loader = new Thread(() -> cmsStorage.getSetting(TYPE, NAME), "blocked-loader");
    loader.start();
    assertTrue(loaderBlocked.await(10, TimeUnit.SECONDS));

    cmsStorage.saveSetting(TYPE, NAME, PAGE_REFERENCE, 2L, 1L);
    releaseLoader.countDown();
    loader.join(TimeUnit.SECONDS.toMillis(10));

    stubSavedSetting();
    // No after-commit callback runs here: the eviction of the load in flight
    // alone keeps its absence out of the cache
    assertNotNull(cmsStorage.getSetting(TYPE, NAME));
  }

  @Test
  public void aSettingThatDoesNotExistIsReadFromTheDatabaseOnce() {
    assertNull(cmsStorage.getSetting(TYPE, NAME));
    assertNull(cmsStorage.getSetting(TYPE, NAME));

    verify(metadataService, times(1)).getMetadataItemsByMetadataTypeAndObject(eq(CMSStorage.METADATA_TYPE),
                                                                              argThat(object -> isSettingObject(object, NAME)));
  }

  @Test
  public void twoAbsentSettingsAreCachedApart() {
    assertNull(cmsStorage.getSetting(TYPE, NAME));
    assertNull(cmsStorage.getSetting(TYPE, "other"));

    verify(metadataService, times(1)).getMetadataItemsByMetadataTypeAndObject(eq(CMSStorage.METADATA_TYPE),
                                                                              argThat(object -> isSettingObject(object, NAME)));
    verify(metadataService, times(1)).getMetadataItemsByMetadataTypeAndObject(eq(CMSStorage.METADATA_TYPE),
                                                                              argThat(object -> isSettingObject(object,
                                                                                                                "other")));
  }

  @Test
  public void aSettingSavedAfterAReadOfItsAbsenceIsFound() throws Exception {
    assertNull(cmsStorage.getSetting(TYPE, NAME));

    cmsStorage.saveSetting(TYPE, NAME, PAGE_REFERENCE, 2L, 1L);
    stubSavedSetting();

    CMSSetting setting = cmsStorage.getSetting(TYPE, NAME);
    assertNotNull(setting);
    assertEquals(PAGE_REFERENCE, setting.getPageReference());
    assertEquals(2L, setting.getSpaceId());
  }

  private void stubSavedSetting() {
    Metadata metadata = new Metadata();
    metadata.setName(PAGE_REFERENCE);
    MetadataItem metadataItem = new MetadataItem();
    metadataItem.setMetadata(metadata);
    metadataItem.setSpaceId(2L);
    when(metadataService.getMetadataItemsByMetadataTypeAndObject(eq(CMSStorage.METADATA_TYPE),
                                                                 argThat(object -> isSettingObject(object, NAME)))).thenReturn(List.of(metadataItem));
  }

  private boolean isSettingObject(MetadataObject object, String name) {
    return object != null && TYPE.equals(object.getType()) && name.equals(object.getId());
  }

}
