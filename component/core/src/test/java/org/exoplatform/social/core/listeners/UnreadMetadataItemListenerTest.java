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
package org.exoplatform.social.core.listeners;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;

import org.exoplatform.commons.search.index.IndexingService;
import org.exoplatform.services.listener.Event;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.jpa.search.ActivityIndexingServiceConnector;
import org.exoplatform.social.core.jpa.storage.SpaceStorage;
import org.exoplatform.social.core.storage.cache.CachedActivityStorage;
import org.exoplatform.social.core.storage.cache.CachedSpaceStorage;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataObject;
import org.exoplatform.social.metadata.model.MetadataType;
import org.exoplatform.social.notification.service.SpaceWebNotificationService;

public class UnreadMetadataItemListenerTest {

  private MetadataService       metadataService;

  private CachedActivityStorage activityStorage;

  private SpaceStorage          spaceStorage;

  private IndexingService       indexingService;

  @Before
  public void setUp() {
    metadataService = mock(MetadataService.class);
    activityStorage = mock(CachedActivityStorage.class);
    spaceStorage = mock(CachedSpaceStorage.class);
    indexingService = mock(IndexingService.class);
  }

  @Test
  public void testUnreadItemCreatedOrUpdatedEvictsNothing() throws Exception {
    MetadataItem item = item(SpaceWebNotificationService.UNREAD_METADATA_TYPE_NAME);
    when(activityStorage.getActivity("55")).thenReturn(mock(ExoSocialActivity.class));

    new MetadataItemAdded(metadataService, activityStorage, spaceStorage, indexingService).onEvent(event(item));
    new MetadataItemModified(metadataService, activityStorage, spaceStorage, indexingService).onEvent(event(item));

    verify(activityStorage, never()).clearActivityByMetadataObject(anyString(), anyString());
    verify(activityStorage, never()).clearActivityCached(anyString());
    verify(activityStorage, never()).clearOwnerStreamCache(anyString());
    verifyNoInteractions(indexingService, spaceStorage, metadataService);
  }

  @Test
  public void testUnreadItemDeletedEvictsNothing() throws Exception {
    MetadataItem item = item(SpaceWebNotificationService.UNREAD_METADATA_TYPE_NAME);

    new MetadataItemDeleted(metadataService, activityStorage, spaceStorage, indexingService).onEvent(event(item));

    verifyNoInteractions(activityStorage, indexingService, spaceStorage, metadataService);
  }

  @Test
  public void testUnreadItemOfRedirectedActivityIsStillMoved() throws Exception {
    MetadataItem item = item(SpaceWebNotificationService.UNREAD_METADATA_TYPE_NAME);
    MetadataObject news = new MetadataObject("news", "9", null, 3L);
    ExoSocialActivity activity = mock(ExoSocialActivity.class);
    when(activity.hasSpecificMetadataObject()).thenReturn(true);
    when(activity.getMetadataObject()).thenReturn(news);
    when(activityStorage.getActivity("55")).thenReturn(activity);

    new MetadataItemAdded(metadataService, activityStorage, spaceStorage, indexingService).onEvent(event(item));

    verify(metadataService).deleteMetadataItem(item.getId(), false);
    verify(metadataService).createMetadataItem(eq(news), any(), any(), anyLong());
    verify(metadataService, never()).deleteMetadataItem(anyLong(), eq(true));
    verify(activityStorage, never()).clearActivityByMetadataObject(anyString(), anyString());
    verify(activityStorage, never()).clearActivityCached(anyString());
    verifyNoInteractions(indexingService);
  }

  @Test
  public void testOtherMetadataItemsStillEvictAndReindex() throws Exception {
    when(activityStorage.clearActivityByMetadataObject("activity", "55")).thenReturn(true);
    for (String type : new String[] { "favorites", "tags", "reactions", "reports" }) {
      new MetadataItemDeleted(metadataService, activityStorage, spaceStorage, indexingService).onEvent(event(item(type)));
    }

    verify(activityStorage, times(4)).clearActivityByMetadataObject("activity", "55");
    verify(indexingService, times(4)).reindex(ActivityIndexingServiceConnector.TYPE, "55");
    verify(metadataService, never()).deleteMetadataItem(anyLong(), anyBoolean());
  }

  private MetadataItem item(String type) {
    Metadata metadata = new Metadata();
    metadata.setName("12");
    metadata.setAudienceId(12L);
    metadata.setType(new MetadataType(6L, type));
    return new MetadataItem(1L, metadata, new MetadataObject("activity", "55"), 12L, System.currentTimeMillis(), null);
  }

  @SuppressWarnings("unchecked")
  private Event<Long, MetadataItem> event(MetadataItem item) {
    Event<Long, MetadataItem> event = mock(Event.class);
    when(event.getData()).thenReturn(item);
    return event;
  }

}
