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
package org.exoplatform.social.core.metadata.storage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.concurrent.ConcurrentFIFOExoCache;
import org.exoplatform.social.core.jpa.storage.dao.jpa.MetadataDAO;
import org.exoplatform.social.core.jpa.storage.dao.jpa.MetadataItemDAO;
import org.exoplatform.social.core.jpa.storage.entity.MetadataEntity;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataKey;
import org.exoplatform.social.metadata.model.MetadataType;

import io.meeds.common.TransactionCallbacks;

@SuppressWarnings({ "rawtypes", "unchecked" })
public class MetadataStorageCacheTest {

  private static final MetadataType TYPE     = new MetadataType(5L, "testType");

  private static final String       NAME     = "testName";

  private static final long         AUDIENCE = 3L;

  private static final MetadataKey  KEY      = new MetadataKey(TYPE.getName(), NAME, AUDIENCE);

  private MetadataDAO               metadataDAO;

  private MetadataStorage           metadataStorage;

  private List<Runnable>            afterCommit = new ArrayList<>();

  private MockedStatic<TransactionCallbacks> transactionCallbacks;

  @Before
  public void setUp() {
    transactionCallbacks = mockStatic(TransactionCallbacks.class);
    transactionCallbacks.when(() -> TransactionCallbacks.afterCompletion(any())).thenAnswer(invocation -> {
      afterCommit.add(invocation.getArgument(0));
      return true;
    });
    metadataDAO = mock(MetadataDAO.class);
    CacheService cacheService = mock(CacheService.class);
    when(cacheService.getCacheInstance("social.metadata")).thenReturn(new ConcurrentFIFOExoCache<>(100));
    when(cacheService.getCacheInstance("social.metadataKey")).thenReturn(new ConcurrentFIFOExoCache<>(100));
    metadataStorage = new MetadataStorage(metadataDAO, mock(MetadataItemDAO.class), cacheService);
    metadataStorage.addMetadataType(TYPE);
  }

  @After
  public void tearDown() {
    transactionCallbacks.close();
  }

  @Test
  public void anAbsenceReadBeforeTheCreationCommitsIsEvictedOnceItCommits() {
    MetadataEntity entity = newEntity(12L, NAME);
    when(metadataDAO.create(any())).thenReturn(entity);
    metadataStorage.createMetadata(newMetadata(0L, NAME));
    // Another thread reads the key before the creation commits: no row yet
    assertNull(metadataStorage.getMetadataByKey(KEY));

    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(entity);
    when(metadataDAO.find(12L)).thenReturn(entity);
    afterCommit.forEach(Runnable::run);

    assertEquals(12L, metadataStorage.getMetadataByKey(KEY).getId());
  }

  @Test
  public void aReadBeforeTheRenameCommitsIsEvictedOnceItCommits() {
    String newName = "renamed";
    MetadataKey newKey = new MetadataKey(TYPE.getName(), newName, AUDIENCE);
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(newEntity(12L, NAME));
    // Each read gets its own row, as another thread's persistence context does:
    // the update renames the row it loads, never the one another thread reads
    when(metadataDAO.find(12L)).thenAnswer(invocation -> newEntity(12L, NAME));
    MetadataEntity renamed = newEntity(12L, newName);
    when(metadataDAO.update(any())).thenReturn(renamed);
    metadataStorage.updateMetadata(newMetadata(12L, newName));
    // Another thread reads both keys before the rename commits: the old row
    assertNotNull(metadataStorage.getMetadataByKey(KEY));
    assertNull(metadataStorage.getMetadataByKey(newKey));

    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(null);
    when(metadataDAO.findMetadata(TYPE.getId(), newName, AUDIENCE)).thenReturn(renamed);
    when(metadataDAO.find(12L)).thenReturn(renamed);
    afterCommit.forEach(Runnable::run);

    assertNull(metadataStorage.getMetadataByKey(KEY));
    assertEquals(newName, metadataStorage.getMetadataByKey(newKey).getName());
    assertEquals(newName, metadataStorage.getMetadataById(12L).getName());
  }

  @Test
  public void aReadBeforeTheDeletionCommitsIsEvictedOnceItCommits() {
    MetadataEntity entity = newEntity(12L, NAME);
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(entity);
    when(metadataDAO.find(12L)).thenReturn(entity);
    metadataStorage.deleteMetadataById(12L);
    // Another thread reads the key before the deletion commits: the row is there
    assertNotNull(metadataStorage.getMetadataByKey(KEY));

    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(null);
    when(metadataDAO.find(12L)).thenReturn(null);
    afterCommit.forEach(Runnable::run);

    assertNull(metadataStorage.getMetadataByKey(KEY));
    assertNull(metadataStorage.getMetadataById(12L));
    // The key was read again after the commit, not left on the deleted id
    verify(metadataDAO, times(2)).findMetadata(TYPE.getId(), NAME, AUDIENCE);
  }

  @Test
  public void anAbsenceLoadInFlightDuringTheCreationIsNotWrittenBack() throws Exception {
    MetadataEntity entity = newEntity(12L, NAME);
    CountDownLatch loaderBlocked = new CountDownLatch(1);
    CountDownLatch releaseLoader = new CountDownLatch(1);
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenAnswer(invocation -> {
      // The load reads the database before the creation commits
      loaderBlocked.countDown();
      releaseLoader.await(10, TimeUnit.SECONDS);
      return null;
    });
    Thread loader = new Thread(() -> metadataStorage.getMetadataByKey(KEY), "blocked-loader");
    loader.start();
    assertTrue(loaderBlocked.await(10, TimeUnit.SECONDS));

    when(metadataDAO.create(any())).thenReturn(entity);
    metadataStorage.createMetadata(newMetadata(0L, NAME));
    releaseLoader.countDown();
    loader.join(TimeUnit.SECONDS.toMillis(10));

    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(entity);
    when(metadataDAO.find(12L)).thenReturn(entity);
    // No after-commit callback runs here: the eviction of the load in flight
    // alone keeps its absence out of the cache
    assertNotNull(metadataStorage.getMetadataByKey(KEY));
  }

  @Test
  public void aLoadByIdInFlightDuringTheUpdateIsNotWrittenBack() throws Exception {
    String newName = "renamed";
    CountDownLatch loaderBlocked = new CountDownLatch(1);
    CountDownLatch releaseLoader = new CountDownLatch(1);
    Thread loader = new Thread(() -> metadataStorage.getMetadataById(12L), "blocked-loader");
    when(metadataDAO.find(12L)).thenAnswer(invocation -> {
      if (Thread.currentThread() == loader) {
        // The load reads the row before the update commits
        loaderBlocked.countDown();
        releaseLoader.await(10, TimeUnit.SECONDS);
      }
      return newEntity(12L, NAME);
    });
    loader.start();
    assertTrue(loaderBlocked.await(10, TimeUnit.SECONDS));

    when(metadataDAO.update(any())).thenReturn(newEntity(12L, newName));
    metadataStorage.updateMetadata(newMetadata(12L, newName));
    releaseLoader.countDown();
    loader.join(TimeUnit.SECONDS.toMillis(10));

    when(metadataDAO.find(12L)).thenReturn(newEntity(12L, newName));
    // No after-commit callback runs here: the eviction of the load in flight
    // alone keeps the old row out of the cache
    assertEquals(newName, metadataStorage.getMetadataById(12L).getName());
  }

  @Test
  public void aMetadataThatDoesNotExistIsReadFromTheDatabaseOnce() {
    assertNull(metadataStorage.getMetadataByKey(KEY));
    assertNull(metadataStorage.getMetadataByKey(KEY));

    verify(metadataDAO, times(1)).findMetadata(TYPE.getId(), NAME, AUDIENCE);
  }

  @Test
  public void aMetadataCreatedAfterAReadOfItsAbsenceIsFoundByItsKey() {
    assertNull(metadataStorage.getMetadataByKey(KEY));
    MetadataEntity entity = newEntity(12L, NAME);
    when(metadataDAO.create(any())).thenReturn(entity);
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(entity);
    when(metadataDAO.find(12L)).thenReturn(entity);

    metadataStorage.createMetadata(newMetadata(0L, NAME));

    Metadata metadata = metadataStorage.getMetadataByKey(KEY);
    assertNotNull(metadata);
    assertEquals(12L, metadata.getId());
  }

  @Test
  public void aFailedCreationLetsTheNextReadOfItsKeyReachTheDatabase() {
    assertNull(metadataStorage.getMetadataByKey(KEY));
    MetadataEntity entity = newEntity(12L, NAME);
    // Another node or thread created it: the unique constraint refuses this one
    when(metadataDAO.create(any())).thenThrow(new IllegalStateException("UC_SOC_METADATA_01"));
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(entity);
    when(metadataDAO.find(12L)).thenReturn(entity);

    Metadata metadataToCreate = newMetadata(0L, NAME);
    assertThrows(IllegalStateException.class, () -> metadataStorage.createMetadata(metadataToCreate));

    Metadata metadata = metadataStorage.getMetadataByKey(KEY);
    assertNotNull(metadata);
    assertEquals(12L, metadata.getId());
  }

  @Test
  public void aDeletedMetadataIsNoLongerFoundByItsKey() {
    MetadataEntity entity = newEntity(12L, NAME);
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(entity);
    when(metadataDAO.find(12L)).thenReturn(entity);
    assertNotNull(metadataStorage.getMetadataByKey(KEY));

    metadataStorage.deleteMetadataById(12L);
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(null);
    when(metadataDAO.find(12L)).thenReturn(null);
    MetadataEntity recreated = newEntity(13L, NAME);
    when(metadataDAO.create(any())).thenReturn(recreated);
    assertNull(metadataStorage.getMetadataByKey(KEY));
    // The key no longer points at the deleted id: its absence was read again
    verify(metadataDAO, times(2)).findMetadata(TYPE.getId(), NAME, AUDIENCE);

    metadataStorage.createMetadata(newMetadata(0L, NAME));
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(recreated);
    when(metadataDAO.find(13L)).thenReturn(recreated);

    assertEquals(13L, metadataStorage.getMetadataByKey(KEY).getId());
  }

  @Test
  public void aRenamedMetadataIsFoundByItsNewKeyAndNoLongerByItsOldOne() {
    String newName = "renamed";
    MetadataKey newKey = new MetadataKey(TYPE.getName(), newName, AUDIENCE);
    MetadataEntity entity = newEntity(12L, NAME);
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(entity);
    when(metadataDAO.find(12L)).thenReturn(entity);
    assertNotNull(metadataStorage.getMetadataByKey(KEY));
    assertNull(metadataStorage.getMetadataByKey(newKey));

    MetadataEntity renamed = newEntity(12L, newName);
    when(metadataDAO.update(any())).thenReturn(renamed);
    metadataStorage.updateMetadata(newMetadata(12L, newName));
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(null);
    when(metadataDAO.findMetadata(TYPE.getId(), newName, AUDIENCE)).thenReturn(renamed);
    when(metadataDAO.find(12L)).thenReturn(renamed);

    assertNull(metadataStorage.getMetadataByKey(KEY));
    assertEquals(newName, metadataStorage.getMetadataByKey(newKey).getName());
  }

  @Test
  public void renamingTheInstanceReadByKeyEvictsItsOldKey() {
    String newName = "renamed";
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(newEntity(12L, NAME));
    // Each read of the row returns its own entity, as another persistence
    // context would, holding the name the database has before the update
    when(metadataDAO.find(12L)).thenAnswer(invocation -> newEntity(12L, NAME));
    Metadata metadata = metadataStorage.getMetadataByKey(KEY);

    metadata.setName(newName);
    when(metadataDAO.update(any())).thenReturn(newEntity(12L, newName));
    metadataStorage.updateMetadata(metadata);
    when(metadataDAO.findMetadata(TYPE.getId(), NAME, AUDIENCE)).thenReturn(null);

    assertNull(metadataStorage.getMetadataByKey(KEY));
  }

  @Test
  public void twoAbsentKeysAreCachedApart() {
    MetadataKey otherKey = new MetadataKey(TYPE.getName(), "other", AUDIENCE);
    when(metadataDAO.findMetadata(anyLong(), anyString(), anyLong())).thenReturn(null);

    assertNull(metadataStorage.getMetadataByKey(KEY));
    assertNull(metadataStorage.getMetadataByKey(otherKey));

    verify(metadataDAO, times(1)).findMetadata(TYPE.getId(), NAME, AUDIENCE);
    verify(metadataDAO, times(1)).findMetadata(TYPE.getId(), "other", AUDIENCE);
  }

  private Metadata newMetadata(long id, String name) {
    Metadata metadata = new Metadata();
    metadata.setId(id);
    metadata.setType(TYPE);
    metadata.setName(name);
    metadata.setAudienceId(AUDIENCE);
    return metadata;
  }

  private MetadataEntity newEntity(long id, String name) {
    MetadataEntity entity = new MetadataEntity();
    entity.setId(id);
    entity.setType(TYPE.getId());
    entity.setName(name);
    entity.setAudienceId(AUDIENCE);
    entity.setCreatedDate(new Date());
    return entity;
  }

}
