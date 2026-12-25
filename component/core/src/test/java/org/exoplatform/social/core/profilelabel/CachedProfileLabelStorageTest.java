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
package org.exoplatform.social.core.profilelabel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.services.cache.concurrent.ConcurrentFIFOExoCache;
import org.exoplatform.services.cache.invalidation.AsyncInvalidationExoCache;
import org.exoplatform.services.cache.invalidation.HashCode;
import org.exoplatform.social.core.jpa.storage.dao.jpa.ProfileLabelDAO;
import org.exoplatform.social.core.jpa.storage.entity.ProfileLabelEntity;
import org.exoplatform.social.core.model.ProfileLabel;
import org.exoplatform.social.core.profilelabel.storage.CachedProfileLabelStorage;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.core.profileproperty.storage.ProfileSettingStorage;

import io.meeds.common.TransactionCallbacks;

/**
 * Unit tests of the cache of {@link CachedProfileLabelStorage}. Each node has
 * its own {@link AsyncInvalidationExoCache}, as a cluster profile builds it,
 * over one replicated cache shared by the nodes.
 */
@SuppressWarnings({ "unchecked", "rawtypes" })
public class CachedProfileLabelStorageTest {

  private static final String                TYPE      = ProfilePropertyService.LABELS_OBJECT_TYPE;

  private final List<ProfileLabelEntity>     store     = new ArrayList<>();

  private final List<Runnable>               callbacks = new ArrayList<>();

  private final AtomicReference<Thread>      blockedLoader   = new AtomicReference<>();

  private final CountDownLatch               loaderBlocked   = new CountDownLatch(1);

  private final CountDownLatch               releaseLoader   = new CountDownLatch(1);

  private final ExoCache                     replicatedCache =
                                                             new SerializingReplicatedCache(CachedProfileLabelStorage.PROFILE_LABELS_CACHE_NAME);

  private long                               sequence;

  private ProfileLabelDAO                    labelDAO;

  private ProfileSettingStorage              settingStorage;

  private CachedProfileLabelStorage          storage;

  private MockedStatic<TransactionCallbacks> transactionCallbacks;

  @Before
  public void setUp() {
    labelDAO = mock(ProfileLabelDAO.class);
    settingStorage = mock(ProfileSettingStorage.class);
    // Settings 1 to 20 exist
    when(settingStorage.getProfileSettingById(any())).thenAnswer(invocation -> {
      Long id = invocation.getArgument(0);
      return id <= 20 ? new ProfilePropertySetting() : null;
    });
    when(labelDAO.findLabelByObjectTypeAndObjectId(anyString(), anyString())).thenAnswer(invocation -> {
      List<ProfileLabel> labels = store.stream()
                                       .filter(e -> e.getObjectType().equals(invocation.getArgument(0))
                                           && e.getObjectId().equals(invocation.getArgument(1)))
                                       .map(e -> new ProfileLabel(e.getId(),
                                                                  e.getObjectId(),
                                                                  e.getObjectType(),
                                                                  e.getLabel(),
                                                                  e.getLanguage()))
                                       .toList();
      if (Thread.currentThread() == blockedLoader.get()) {
        loaderBlocked.countDown();
        await(releaseLoader);
      }
      return labels;
    });
    when(labelDAO.find(any())).thenAnswer(invocation -> store.stream()
                                                            .filter(e -> e.getId().equals(invocation.getArgument(0)))
                                                            .findFirst()
                                                            .map(this::copy)
                                                            .orElse(null));
    when(labelDAO.create(any())).thenAnswer(invocation -> {
      ProfileLabelEntity entity = invocation.getArgument(0);
      entity.setId(++sequence);
      store.add(copy(entity));
      return entity;
    });
    when(labelDAO.update(any())).thenAnswer(invocation -> {
      ProfileLabelEntity entity = invocation.getArgument(0);
      store.removeIf(e -> e.getId().equals(entity.getId()));
      store.add(copy(entity));
      return entity;
    });
    doAnswer(invocation -> {
      ProfileLabelEntity entity = invocation.getArgument(0);
      store.removeIf(e -> e.getId().equals(entity.getId()));
      return null;
    }).when(labelDAO).delete(any());
    transactionCallbacks = mockStatic(TransactionCallbacks.class);
    transactionCallbacks.when(() -> TransactionCallbacks.afterCompletion(any(Runnable.class))).thenAnswer(invocation -> {
      callbacks.add(invocation.getArgument(0));
      return true;
    });
    storage = newNode();
  }

  @After
  public void tearDown() {
    transactionCallbacks.close();
  }

  @Test
  public void testLabelsOfSeveralObjectsAreReadOnce() {
    save("1", "Name");
    clearInvocations(labelDAO);
    for (int i = 0; i < 3; i++) {
      for (int id = 1; id <= 12; id++) {
        assertEquals(id == 1 ? 1 : 0, find(TYPE, String.valueOf(id)).size());
      }
    }
    // Once per object, the empty lists included
    verify(labelDAO, times(12)).findLabelByObjectTypeAndObjectId(anyString(), anyString());
  }

  @Test
  public void testCallerCannotChangeTheCachedLabels() {
    save("1", "Name");
    ProfileLabel first = find(TYPE, "1").get(0);
    first.setLabel("changed");
    ProfileLabel second = find(TYPE, "1").get(0);
    assertNotSame(first, second);
    assertEquals("Name", second.getLabel());
  }

  @Test
  public void testUnknownObjectsAreNotCached() {
    for (String[] key : new String[][] { { TYPE, "999" }, { TYPE, "abc" }, { TYPE, "007" }, { TYPE, "-1" },
        { "other", "1" }, { "PROFILEPROPERTY", "1" } }) {
      clearInvocations(labelDAO);
      assertEquals(0, find(key[0], key[1]).size());
      assertEquals(0, find(key[0], key[1]).size());
      verify(labelDAO, times(2)).findLabelByObjectTypeAndObjectId(key[0], key[1]);
    }
    verify(settingStorage, never()).getProfileSettingById(7L);
  }

  @Test
  public void testCreateEvicts() {
    assertEquals(0, find(TYPE, "1").size());
    save("1", "Name");
    assertEquals("Name", find(TYPE, "1").get(0).getLabel());
  }

  @Test
  public void testUpdateEvictsTheFormerAndTheNewObject() {
    ProfileLabel label = save("1", "Name");
    assertEquals(1, find(TYPE, "1").size());
    assertEquals(0, find(TYPE, "2").size());
    label.setObjectId("2");
    label.setLabel("Moved");
    storage.saveLabel(label, false);
    assertEquals(0, find(TYPE, "1").size());
    assertEquals("Moved", find(TYPE, "2").get(0).getLabel());
  }

  @Test
  public void testWriteWithOtherCaseEvicts() {
    assertEquals(0, find(TYPE, "1").size());
    storage.saveLabel(new ProfileLabel(null, "1", "PROFILEPROPERTY", "Name", "en"), true);
    clearInvocations(labelDAO);
    find(TYPE, "1");
    verify(labelDAO).findLabelByObjectTypeAndObjectId(TYPE, "1");
  }

  @Test
  public void testDeleteEvicts() {
    ProfileLabel label = save("1", "Name");
    assertEquals(1, find(TYPE, "1").size());
    storage.deleteLabel(label.getId());
    assertEquals(0, find(TYPE, "1").size());
  }

  @Test
  public void testLabelsReadBeforeCommitAreEvictedOnCompletion() {
    save("1", "Name");
    find(TYPE, "1");
    clearInvocations(labelDAO);
    callbacks.forEach(Runnable::run);
    find(TYPE, "1");
    verify(labelDAO).findLabelByObjectTypeAndObjectId(TYPE, "1");
  }

  @Test
  public void testAWriteEvictsTheOtherNode() {
    CachedProfileLabelStorage otherNode = newNode();
    assertEquals(0, otherNode.findLabelByObjectTypeAndObjectId(TYPE, "1").size());
    save("1", "Name");
    assertEquals("Name", otherNode.findLabelByObjectTypeAndObjectId(TYPE, "1").get(0).getLabel());
  }

  @Test
  public void testALoadInFlightDuringAWriteIsNotCached() throws Exception {
    FutureTask<List<ProfileLabel>> inFlight = new FutureTask<>(() -> find(TYPE, "1"));
    startBlockedLoader(inFlight);
    save("1", "Name");
    releaseLoader.countDown();
    assertEquals("Read before the write", 0, inFlight.get(10, TimeUnit.SECONDS).size());
    assertEquals("Name", find(TYPE, "1").get(0).getLabel());
  }

  @Test
  public void testAReaderWaitingForTheLoadOfAnUnknownObjectReadsItself() throws Exception {
    FutureTask<List<ProfileLabel>> loading = new FutureTask<>(() -> find(TYPE, "999"));
    startBlockedLoader(loading);
    FutureTask<List<ProfileLabel>> waiting = new FutureTask<>(() -> find(TYPE, "999"));
    Thread waiter = new Thread(waiting, "waiting-reader");
    waiter.start();
    long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(10);
    while (waiter.getState() != Thread.State.WAITING && System.currentTimeMillis() < deadline) {
      Thread.sleep(10);
    }
    assertEquals(Thread.State.WAITING, waiter.getState());
    releaseLoader.countDown();
    assertEquals(0, loading.get(10, TimeUnit.SECONDS).size());
    assertEquals(0, waiting.get(10, TimeUnit.SECONDS).size());
    verify(labelDAO, times(2)).findLabelByObjectTypeAndObjectId(TYPE, "999");
  }

  @Test
  public void testAFailedWriteStillEvicts() {
    assertEquals(0, find(TYPE, "1").size());
    doAnswer(invocation -> {
      ProfileLabelEntity entity = invocation.getArgument(0);
      entity.setId(++sequence);
      store.add(copy(entity));
      throw new IllegalStateException("Failure after the insert");
    }).when(labelDAO).create(any());
    assertThrows(IllegalStateException.class, () -> save("1", "Name"));
    List<ProfileLabel> labels = find(TYPE, "1");
    assertEquals(1, labels.size());

    doAnswer(invocation -> {
      store.clear();
      throw new IllegalStateException("Failure after the delete");
    }).when(labelDAO).delete(any());
    assertThrows(IllegalStateException.class, () -> storage.deleteLabel(labels.get(0).getId()));
    assertEquals(0, find(TYPE, "1").size());
  }

  @Test
  public void testAWriteWithTrailingSpacesEvicts() {
    for (ProfileLabel written : List.of(new ProfileLabel(null, "1", TYPE + " ", "Name", "en"),
                                        new ProfileLabel(null, "1 ", TYPE, "Name", "fr"))) {
      find(TYPE, "1");
      storage.saveLabel(written, true);
      clearInvocations(labelDAO);
      find(TYPE, "1");
      verify(labelDAO).findLabelByObjectTypeAndObjectId(TYPE, "1");
    }
  }

  private CachedProfileLabelStorage newNode() {
    CacheService cacheService = mock(CacheService.class);
    when(cacheService.getCacheInstance(anyString())).thenReturn(new AsyncInvalidationExoCache(replicatedCache));
    return new CachedProfileLabelStorage(cacheService, labelDAO, settingStorage);
  }

  private void startBlockedLoader(FutureTask<?> task) {
    Thread loader = new Thread(task, "blocked-loader");
    blockedLoader.set(loader);
    loader.start();
    await(loaderBlocked);
  }

  private static void await(CountDownLatch latch) {
    try {
      if (!latch.await(10, TimeUnit.SECONDS)) {
        throw new IllegalStateException("Timed out");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  private List<ProfileLabel> find(String objectType, String objectId) {
    return storage.findLabelByObjectTypeAndObjectId(objectType, objectId);
  }

  private ProfileLabel save(String objectId, String label) {
    return storage.saveLabel(new ProfileLabel(null, objectId, TYPE, label, "en"), true);
  }

  private ProfileLabelEntity copy(ProfileLabelEntity source) {
    ProfileLabelEntity entity = new ProfileLabelEntity();
    entity.setId(source.getId());
    entity.setObjectId(source.getObjectId());
    entity.setObjectType(source.getObjectType());
    entity.setLabel(source.getLabel());
    entity.setLanguage(source.getLanguage());
    return entity;
  }

  /**
   * The cache a cluster profile replicates: a node puts a hash of its value,
   * the other nodes receive the hash after its externalization, without the
   * value.
   */
  private static class SerializingReplicatedCache extends ConcurrentFIFOExoCache<Serializable, HashCode<Object>> {

    SerializingReplicatedCache(String name) {
      super(name, 1000);
    }

    @Override
    public void put(Serializable key, HashCode<Object> value) {
      super.put(key, externalize(value));
    }

    private static HashCode<Object> externalize(HashCode<Object> value) {
      try {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
          output.writeObject(value);
        }
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
          return (HashCode<Object>) input.readObject();
        }
      } catch (IOException | ClassNotFoundException e) {
        throw new IllegalStateException(e);
      }
    }
  }
}
