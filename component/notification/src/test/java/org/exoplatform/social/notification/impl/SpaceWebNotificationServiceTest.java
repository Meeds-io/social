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
package org.exoplatform.social.notification.impl;

import static org.exoplatform.social.notification.impl.SpaceWebNotificationServiceImpl.APPLICATION_SUB_ITEM_IDS;
import static org.exoplatform.social.notification.service.SpaceWebNotificationService.NOTIFICATION_ALL_READ_EVENT_NAME;
import static org.exoplatform.social.notification.service.SpaceWebNotificationService.NOTIFICATION_READ_EVENT_NAME;
import static org.exoplatform.social.notification.service.SpaceWebNotificationService.NOTIFICATION_UNREAD_EVENT_NAME;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.PessimisticLockException;

import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.LockAcquisitionException;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.slf4j.LoggerFactory;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.model.NotificationInfo;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.api.notification.plugin.BaseNotificationPlugin;
import org.exoplatform.commons.api.notification.service.setting.PluginSettingService;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.notification.impl.NotificationContextImpl;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataKey;
import org.exoplatform.social.metadata.model.MetadataObject;
import org.exoplatform.social.metadata.model.MetadataType;
import org.exoplatform.social.notification.AbstractCoreTest;
import org.exoplatform.social.notification.channel.SpaceWebChannel;
import org.exoplatform.social.notification.model.SpaceWebNotificationItem;
import org.exoplatform.social.notification.plugin.SpaceWebNotificationPlugin;
import org.exoplatform.social.notification.service.SpaceWebNotificationService;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.identity.model.Identity;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

@RunWith(MockitoJUnitRunner.class)
public class SpaceWebNotificationServiceTest extends AbstractCoreTest {

  private static final String                    ACTIVITY_ID_PROP     = "activityId";

  private static final String                    METADATA_TYPE_NAME   = "unread";

  private static final String                    activityId           = "5556";

  private static final String                    METADATA_OBJECT_TYPE =
                                                                      ExoSocialActivityImpl.DEFAULT_ACTIVITY_METADATA_OBJECT_TYPE;

  private static final long                      userIdentityId       = 15L;

  private static final long                      spaceId              = 12L;

  @Mock
  private MetadataService                        metadataService;

  @Mock
  private ListenerService                        listenerService;

  @Mock
  private PluginSettingService                   pluginSettingService;

  @Mock
  IdentityManager                                identityManager;                                                                 // NOSONAR

  @Mock
  SpaceService                                   spaceService; 
  
  private static SpaceWebNotificationServiceImpl spaceWebNotificationService;

  @Before
  public void setUp() throws Exception {
    super.setUp();
    spaceWebNotificationService = new SpaceWebNotificationServiceImpl(getContainer(),
                                                                      metadataService,
                                                                      pluginSettingService,
                                                                      listenerService,
                                                                      identityManager,
                                                                      spaceService);
  }

  @Test
  public void testMarkAsUnread() throws Exception {
    assertThrows(IllegalArgumentException.class, () -> spaceWebNotificationService.markAsRead(null));

    SpaceWebNotificationItem spaceWebNotificationItem = new SpaceWebNotificationItem(METADATA_OBJECT_TYPE,
                                                                                     activityId,
                                                                                     userIdentityId,
                                                                                     spaceId);

    MetadataKey metadataKey = new MetadataKey(METADATA_TYPE_NAME, String.valueOf(userIdentityId), userIdentityId);
    MetadataObject metadataObject = new MetadataObject(METADATA_OBJECT_TYPE,
                                                       activityId,
                                                       null,
                                                       spaceId);
    spaceWebNotificationService = new SpaceWebNotificationServiceImpl(getContainer(),
                                                                      metadataService,
                                                                      pluginSettingService,
                                                                      listenerService,
                                                                      identityManager,
                                                                      spaceService);

    assertThrows(IllegalArgumentException.class, () -> spaceWebNotificationService.markAsUnread(null));
    assertThrows(IllegalArgumentException.class, // NOSONAR
                 () -> spaceWebNotificationService.markAsUnread(new SpaceWebNotificationItem(null,
                                                                                             "itemId",
                                                                                             userIdentityId,
                                                                                             spaceId)));
    assertThrows(IllegalArgumentException.class, // NOSONAR
                 () -> spaceWebNotificationService.markAsUnread(new SpaceWebNotificationItem("appName",
                                                                                             null,
                                                                                             userIdentityId,
                                                                                             spaceId)));
    assertThrows(IllegalArgumentException.class, // NOSONAR
                 () -> spaceWebNotificationService.markAsUnread(new SpaceWebNotificationItem("appName",
                                                                                             "itemId",
                                                                                             0,
                                                                                             spaceId)));
    assertThrows(IllegalArgumentException.class, // NOSONAR
                 () -> spaceWebNotificationService.markAsUnread(new SpaceWebNotificationItem("appName",
                                                                                             "itemId",
                                                                                             userIdentityId,
                                                                                             0)));

    spaceWebNotificationService.markAsUnread(spaceWebNotificationItem);
    verify(metadataService, times(1)).createMetadataItem(eq(metadataObject), eq(metadataKey), any(), eq(userIdentityId));
    verify(listenerService, times(1)).broadcast(NOTIFICATION_UNREAD_EVENT_NAME, spaceWebNotificationItem, userIdentityId);
  }

  @Test
  public void testMarkAllAsReadUntil() {
    long timeMillis = System.currentTimeMillis();
    spaceWebNotificationService.markAllAsReadUntil(timeMillis);
    verify(metadataService).deleteByMetadataItemsTypeAndUntilCreationDate(METADATA_TYPE_NAME, timeMillis);
  }

  @Test
  public void testDispatchNotification() throws Exception {
    SpaceWebNotificationItem spaceWebNotificationItem = new SpaceWebNotificationItem(METADATA_OBJECT_TYPE,
                                                                                     activityId,
                                                                                     userIdentityId,
                                                                                     0);

    SpaceWebNotificationPlugin spaceWebNotificationPlugin = mock(SpaceWebNotificationPlugin.class);
    spaceWebNotificationService.addPlugin(spaceWebNotificationPlugin);

    String username = "testuser";
    NotificationInfo notificationInfo = mock(NotificationInfo.class);
    BaseNotificationPlugin notificationPlugin = mock(BaseNotificationPlugin.class);
    when(notificationPlugin.getId()).thenReturn("notificationPlugin");
    PluginKey pluginKey = new PluginKey(notificationPlugin);
    when(notificationInfo.getKey()).thenReturn(pluginKey);

    when(spaceWebNotificationPlugin.getSpaceApplicationItem(notificationInfo, username)).thenReturn(spaceWebNotificationItem);
    when(spaceWebNotificationPlugin.isManagedPlugin(pluginKey)).thenReturn(true);

    spaceWebNotificationService.dispatch(notificationInfo, username);

    verify(spaceWebNotificationPlugin, times(1)).getSpaceApplicationItem(notificationInfo, username);
    verifyNoInteractions(metadataService, listenerService);

    spaceWebNotificationItem.setSpaceId(spaceId);

    spaceWebNotificationService.dispatch(notificationInfo, username);

    verify(metadataService, times(1)).createMetadataItem(any(), any(), any(), anyLong());
    verify(listenerService, times(1)).broadcast(NOTIFICATION_UNREAD_EVENT_NAME, spaceWebNotificationItem, userIdentityId);
  }

  @Test
  public void testDispatchToSeveralUsersMarksEachObjectOnce() throws Exception {
    Map<String, SpaceWebNotificationItem> items = new HashMap<>();
    items.put("john", newItem(activityId, 1l));
    items.put("mary", newItem(activityId, 2l));
    items.put("demo", newItem("7777", 3l));
    NotificationInfo notification = addPluginGiving(items);
    Map<Long, Map<String, String>> properties = new HashMap<>();
    when(metadataService.replaceUsersMetadataItems(eq(METADATA_TYPE_NAME), any(), any(), any())).thenAnswer(invocation -> {
      List<Long> userIds = invocation.getArgument(2);
      BiFunction<Long, List<MetadataItem>, Map<String, String>> provider = invocation.getArgument(3);
      userIds.forEach(userId -> {
        List<MetadataItem> replaced = userId == 1l ? Collections.singletonList(itemWithSubItem("previous"))
                                                   : Collections.emptyList();
        properties.put(userId, provider.apply(userId, replaced));
      });
      return Collections.emptyList();
    });

    spaceWebNotificationService.dispatch(notification, Arrays.asList("mary", "john", "demo", "guest"));

    verify(metadataService).replaceUsersMetadataItems(eq(METADATA_TYPE_NAME),
                                                      eq(newMetadataObject(activityId)),
                                                      eq(Arrays.asList(1l, 2l)),
                                                      any());
    verify(metadataService).replaceUsersMetadataItems(eq(METADATA_TYPE_NAME),
                                                      eq(newMetadataObject("7777")),
                                                      eq(Collections.singletonList(3l)),
                                                      any());
    assertEquals(new HashSet<>(Arrays.asList("previous", "comment")),
                 new HashSet<>(Arrays.asList(properties.get(1l).get(APPLICATION_SUB_ITEM_IDS).split(","))));
    assertEquals("comment", properties.get(2l).get(APPLICATION_SUB_ITEM_IDS));
    assertEquals(activityId, properties.get(1l).get(ACTIVITY_ID_PROP));
    for (String username : items.keySet()) {
      SpaceWebNotificationItem item = items.get(username);
      verify(listenerService).broadcast(NOTIFICATION_UNREAD_EVENT_NAME, item, item.getUserId());
    }
    verify(metadataService, never()).createMetadataItem(any(), any(), any(), anyLong());
  }

  @Test
  public void testDispatchToSeveralUsersMarksOneByOneWhenTheGroupFails() throws Exception {
    Map<String, SpaceWebNotificationItem> items = new HashMap<>();
    items.put("john", newItem(activityId, 1l));
    items.put("mary", newItem(activityId, 2l));
    NotificationInfo notification = addPluginGiving(items);
    when(metadataService.replaceUsersMetadataItems(any(), any(), any(), any())).thenThrow(new IllegalStateException("A unique key"));

    spaceWebNotificationService.dispatch(notification, Arrays.asList("john", "mary"));

    verify(metadataService, times(2)).createMetadataItem(eq(newMetadataObject(activityId)), any(), any(), anyLong());
    for (SpaceWebNotificationItem item : items.values()) {
      verify(listenerService).broadcast(NOTIFICATION_UNREAD_EVENT_NAME, item, item.getUserId());
    }
  }

  @Test
  public void testDispatchToSeveralUsersTracesAReadMeanwhileForDebuggingOnly() throws Exception {
    ILoggingEvent event = dispatchWithFailingGroup(new ConcurrentModificationException("Read meanwhile"));

    assertEquals(Level.DEBUG, event.getLevel());
    assertNull(event.getThrowableProxy());
  }

  @Test
  public void testDispatchToSeveralUsersTracesADuplicateKeyForDebuggingOnly() throws Exception {
    ConstraintViolationException duplicateKey = new ConstraintViolationException("Duplicate entry",
                                                                                 new SQLException(),
                                                                                 "UC_SOC_METADATA_01");

    ILoggingEvent event = dispatchWithFailingGroup(new PersistenceException("Error while committing", duplicateKey));

    assertEquals(Level.DEBUG, event.getLevel());
    assertNull(event.getThrowableProxy());
  }

  @Test
  public void testDispatchToSeveralUsersWarnsWithTheTraceOfAnotherFailure() throws Exception {
    ILoggingEvent event = dispatchWithFailingGroup(new IllegalStateException("No connection"));

    assertEquals(Level.WARN, event.getLevel());
    assertNotNull(event.getThrowableProxy());
  }

  @Test
  public void testDispatchMarksAUserAgainAfterALockFailure() throws Exception {
    failTheGroup("john", "mary", "demo");
    when(metadataService.createMetadataItem(any(), any(), any(), eq(1l)))
        .thenThrow(new PessimisticLockException("Deadlock found"))
        .thenReturn(null);
    when(metadataService.createMetadataItem(any(), any(), any(), eq(2l)))
        .thenThrow(new LockTimeoutException("Lock wait timeout exceeded"))
        .thenReturn(null);
    when(metadataService.createMetadataItem(any(), any(), any(), eq(3l)))
        .thenThrow(new PersistenceException("Error while committing", new LockAcquisitionException("Deadlock", new SQLException())))
        .thenReturn(null);

    List<ILoggingEvent> events = dispatchCapturingLogs("john", "mary", "demo");

    assertTrue(events.stream().noneMatch(event -> event.getLevel() == Level.WARN));
    for (long userId = 1; userId <= 3; userId++) {
      verify(metadataService, times(2)).createMetadataItem(any(), any(), any(), eq(userId));
      verify(listenerService).broadcast(eq(NOTIFICATION_UNREAD_EVENT_NAME), any(), eq(userId));
    }
  }

  @Test
  public void testDispatchWarnsOnceWhenTheSecondTryFailsOnALockToo() throws Exception {
    failTheGroup("john");
    PessimisticLockException deadlock = new PessimisticLockException("Deadlock found");
    when(metadataService.createMetadataItem(any(), any(), any(), eq(1l))).thenThrow(deadlock)
                                                                          .thenThrow(deadlock)
                                                                          .thenReturn(null);

    List<ILoggingEvent> events = dispatchCapturingLogs("john");

    assertEquals(1, events.stream().filter(event -> event.getLevel() == Level.WARN).count());
    verify(metadataService, times(2)).createMetadataItem(any(), any(), any(), eq(1l));
    verifyNoInteractions(listenerService);
  }

  @Test
  public void testDispatchDoesNotTryAgainAfterAnotherFailure() throws Exception {
    failTheGroup("john");
    when(metadataService.createMetadataItem(any(), any(), any(), eq(1l))).thenThrow(new IllegalStateException("No connection"))
                                                                          .thenReturn(null);

    List<ILoggingEvent> events = dispatchCapturingLogs("john");

    assertEquals(1, events.stream().filter(event -> event.getLevel() == Level.WARN).count());
    verify(metadataService).createMetadataItem(any(), any(), any(), eq(1l));
    verifyNoInteractions(listenerService);
  }

  /**
   * Makes the write of a group fail, for users whose identity ids follow their
   * order in the list, from 1
   */
  private void failTheGroup(String... usernames) throws Exception {
    Map<String, SpaceWebNotificationItem> items = new HashMap<>();
    for (int i = 0; i < usernames.length; i++) {
      items.put(usernames[i], newItem(activityId, i + 1l));
    }
    addPluginGiving(items);
    when(metadataService.replaceUsersMetadataItems(any(), any(), any(), any()))
        .thenThrow(new ConcurrentModificationException("Read meanwhile"));
  }

  private List<ILoggingEvent> dispatchCapturingLogs(String... usernames) {
    Logger logger = (Logger) LoggerFactory.getLogger(SpaceWebNotificationServiceImpl.class);
    Level level = logger.getLevel();
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
    logger.setLevel(Level.DEBUG);
    try {
      spaceWebNotificationService.dispatch(NotificationInfo.instance().key("notificationPlugin"), Arrays.asList(usernames));
    } finally {
      logger.setLevel(level);
      logger.detachAppender(appender);
    }
    return appender.list;
  }

  /** The only line logged when the group of two users fails that way */
  private ILoggingEvent dispatchWithFailingGroup(RuntimeException failure) throws Exception {
    Map<String, SpaceWebNotificationItem> items = new HashMap<>();
    items.put("john", newItem(activityId, 1l));
    items.put("mary", newItem(activityId, 2l));
    addPluginGiving(items);
    when(metadataService.replaceUsersMetadataItems(any(), any(), any(), any())).thenThrow(failure);

    List<ILoggingEvent> events = dispatchCapturingLogs("john", "mary");

    verify(metadataService, times(2)).createMetadataItem(eq(newMetadataObject(activityId)), any(), any(), anyLong());
    assertEquals(1, events.size());
    return events.get(0);
  }

  @Test
  public void testDispatchToSeveralUsersServesTheOthersWhenOneItemFails() throws Exception {
    SpaceWebNotificationPlugin plugin = mock(SpaceWebNotificationPlugin.class);
    when(plugin.isManagedPlugin(any())).thenReturn(true);
    when(plugin.getSpaceApplicationItem(any(NotificationInfo.class), eq("john"))).thenReturn(newItem(activityId, 1l));
    when(plugin.getSpaceApplicationItem(any(NotificationInfo.class), eq("mary")))
        .thenThrow(new IllegalStateException("No item for mary"));
    when(plugin.getSpaceApplicationItem(any(NotificationInfo.class), eq("demo"))).thenReturn(newItem(activityId, 3l));
    spaceWebNotificationService.addPlugin(plugin);

    spaceWebNotificationService.dispatch(NotificationInfo.instance().key("notificationPlugin"),
                                         Arrays.asList("john", "mary", "demo"));

    verify(metadataService).replaceUsersMetadataItems(eq(METADATA_TYPE_NAME),
                                                      eq(newMetadataObject(activityId)),
                                                      eq(Arrays.asList(1l, 3l)),
                                                      any());
  }

  @Test
  public void testChannelDispatchesTheUsersAtOnce() throws Exception {
    SpaceWebNotificationService service = mock(SpaceWebNotificationService.class);
    NotificationInfo notification = NotificationInfo.instance().key("notificationPlugin");
    NotificationContext context = NotificationContextImpl.cloneInstance().setNotificationInfo(notification);

    new SpaceWebChannel(service).dispatch(context, Arrays.asList("john", "mary"));

    verify(service).dispatch(notification, Arrays.asList("john", "mary"));
  }

  private NotificationInfo addPluginGiving(Map<String, SpaceWebNotificationItem> items) {
    SpaceWebNotificationPlugin plugin = mock(SpaceWebNotificationPlugin.class);
    when(plugin.isManagedPlugin(any())).thenReturn(true);
    when(plugin.getSpaceApplicationItem(any(NotificationInfo.class), anyString())).thenAnswer(invocation -> {
      NotificationInfo notification = invocation.getArgument(0);
      String username = invocation.getArgument(1);
      assertEquals(username, notification.getTo());
      SpaceWebNotificationItem item = items.get(username);
      return item == null ? null : item.clone();
    });
    spaceWebNotificationService.addPlugin(plugin);
    return NotificationInfo.instance().key("notificationPlugin");
  }

  private SpaceWebNotificationItem newItem(String itemId, long userId) {
    SpaceWebNotificationItem item = new SpaceWebNotificationItem(METADATA_OBJECT_TYPE, itemId, userId, spaceId);
    item.setActivityId(itemId);
    item.addApplicationSubItem("comment");
    return item;
  }

  private MetadataObject newMetadataObject(String itemId) {
    return new MetadataObject(METADATA_OBJECT_TYPE, itemId, null, spaceId);
  }

  private MetadataItem itemWithSubItem(String subItemId) {
    return new MetadataItem(1l,
                            newMetadata(),
                            newMetadataObject(activityId),
                            userIdentityId,
                            System.currentTimeMillis(),
                            Collections.singletonMap(APPLICATION_SUB_ITEM_IDS, subItemId));
  }

  @Test
  public void testMarkAsUnreadWithSubItems() throws Exception {
    SpaceWebNotificationItem spaceWebNotificationItem = new SpaceWebNotificationItem(METADATA_OBJECT_TYPE,
                                                                                     activityId,
                                                                                     userIdentityId,
                                                                                     spaceId);
    String itemId1 = "subItem1";
    spaceWebNotificationItem.setActivityId(activityId);
    spaceWebNotificationItem.addApplicationSubItem(itemId1);
    spaceWebNotificationItem.setActivityActionType("Like");

    MetadataKey metadataKey = new MetadataKey(METADATA_TYPE_NAME, String.valueOf(userIdentityId), userIdentityId);
    MetadataObject metadataObject = new MetadataObject(METADATA_OBJECT_TYPE,
                                                       activityId,
                                                       null,
                                                       spaceId);
    spaceWebNotificationService.markAsUnread(spaceWebNotificationItem);

    verify(metadataService, times(1)).createMetadataItem(eq(metadataObject),
                                                         eq(metadataKey),
                                                         argThat(
                                                           props -> 
                                                             props != null && props.size() == 3
                                                                 && itemId1.equals(props.get("applicationSubItemIds"))
                                                                 && spaceWebNotificationItem.getActivityId().equals(props.get(ACTIVITY_ID_PROP))
                                                         ),
                                                         eq(userIdentityId));
    verify(listenerService, times(1)).broadcast(NOTIFICATION_UNREAD_EVENT_NAME, spaceWebNotificationItem, userIdentityId);
  }

  @Test
  public void testMarkAsUnreadWithExistingSubItems() throws Exception {
    String itemId1 = "subItem1";
    Map<String, String> properties = Collections.singletonMap(APPLICATION_SUB_ITEM_IDS, itemId1);
    MetadataKey metadataKey = new MetadataKey(METADATA_TYPE_NAME, String.valueOf(userIdentityId), userIdentityId);
    MetadataObject metadataObject = new MetadataObject(METADATA_OBJECT_TYPE,
                                                       activityId,
                                                       null,
                                                       spaceId);
    MetadataItem metadataItem = new MetadataItem(1l,
                                                 newMetadata(),
                                                 metadataObject,
                                                 userIdentityId,
                                                 spaceId,
                                                 properties);
    when(metadataService.getMetadataItemsByMetadataAndObject(metadataKey,
                                                             metadataObject))
                                                                             .thenReturn(Collections.singletonList(metadataItem));
    SpaceWebNotificationItem spaceWebNotificationItem = new SpaceWebNotificationItem(METADATA_OBJECT_TYPE,
                                                                                     activityId,
                                                                                     userIdentityId,
                                                                                     spaceId);
    String itemId2 = "subItem2";
    spaceWebNotificationItem.addApplicationSubItem(itemId2);
    spaceWebNotificationItem.setActivityId(activityId);
    spaceWebNotificationItem.setActivityActionType("Like");
    spaceWebNotificationService.markAsUnread(spaceWebNotificationItem);

    verify(metadataService, times(1)).createMetadataItem(eq(metadataObject),
                                                         eq(metadataKey),
                                                         argThat(
                                                           props -> 
                                                             props != null && props.size() == 3
                                                                 && (itemId1 + "," + itemId2).equals(props.get("applicationSubItemIds"))
                                                                 && spaceWebNotificationItem.getActivityId().equals(props.get(ACTIVITY_ID_PROP))
                                                         ),
                                                         eq(userIdentityId));

    verify(listenerService, times(1)).broadcast(NOTIFICATION_UNREAD_EVENT_NAME, spaceWebNotificationItem, userIdentityId);
  }

  private Metadata newMetadata() {
    return new Metadata(7l,
                        new MetadataType(6l, METADATA_TYPE_NAME),
                        METADATA_OBJECT_TYPE,
                        spaceId,
                        userIdentityId,
                        System.currentTimeMillis(),
                        null);
  }

  @Test
  public void testMarkAllAsRead() throws Exception {
    MetadataKey userKey = new MetadataKey(METADATA_TYPE_NAME, String.valueOf(userIdentityId), userIdentityId);
    spaceWebNotificationService.markAllAsRead(userIdentityId, spaceId);
    verify(metadataService, times(1)).deleteByMetadataKeyAndSpaceIdAndCreatorId(userKey, spaceId, userIdentityId);
    verify(listenerService, times(1)).broadcast(NOTIFICATION_ALL_READ_EVENT_NAME,
                                                new SpaceWebNotificationItem(null, null, userIdentityId, spaceId),
                                                userIdentityId);

    spaceWebNotificationService.markAllAsRead(userIdentityId);
    verify(metadataService, times(1)).deleteByMetadataKeyAndCreatorId(userKey, userIdentityId);
    verify(listenerService, times(1)).broadcast(NOTIFICATION_ALL_READ_EVENT_NAME,
                                                new SpaceWebNotificationItem(null, null, userIdentityId, 0l),
                                                userIdentityId);
  }

  @Test
  public void testCountUnreadItemsByApplication() throws Exception {
    Map<String, Long> expectedResult = Collections.singletonMap("activity", 5l);
    when(metadataService.countMetadataItemsByMetadataTypeAndAudienceId(METADATA_TYPE_NAME,
                                                                       userIdentityId,
                                                                       spaceId)).thenReturn(expectedResult);
    Map<String, Long> result = spaceWebNotificationService.countUnreadItemsByApplication(userIdentityId, spaceId);
    assertEquals(expectedResult, result);
  }

  @Test
  public void testCountUnreadActivities() {
    Map<Long, Long> expectedResult = Collections.singletonMap(spaceId, 5l);
    String username = "test";
    Identity identity = mock(Identity.class);
    when(identityManager.getOrCreateUserIdentity(username)).thenReturn(identity);
    when(identity.getId()).thenReturn(String.valueOf(userIdentityId));
    when(spaceService.getMemberSpacesIds(username, 0, -1)).thenReturn(Collections.singletonList(String.valueOf(spaceId)));
    when(metadataService.countMetadataItemsByMetadataTypeAndSpacesIdAndCreatorId(METADATA_TYPE_NAME,
                                                                                 userIdentityId,
                                                                                 Collections.singletonList(spaceId))).thenReturn(expectedResult);

    long result = spaceWebNotificationService.countUnreadActivities(username);
    assertEquals(5l, result);
  }

  @Test
  public void testCountUnreadActivitiesBySpace() throws IllegalAccessException, ObjectNotFoundException {
    Map<Long, Long> expectedResult = Collections.singletonMap(spaceId, 5l);
    when(metadataService.countMetadataItemsByMetadataTypeAndSpacesIdAndCreatorId(METADATA_TYPE_NAME,
                                                                                 userIdentityId,
                                                                                 Collections.singletonList(spaceId))).thenReturn(expectedResult);
    String username = "test";
    Identity identity = mock(Identity.class);
    when(identityManager.getOrCreateUserIdentity(username)).thenReturn(identity);
    when(identity.getId()).thenReturn(String.valueOf(userIdentityId));

    assertThrows(ObjectNotFoundException.class, () -> spaceWebNotificationService.countUnreadActivitiesBySpace(username, spaceId));

    Space space = mock(Space.class);
    when(spaceService.getSpaceById(String.valueOf(spaceId))).thenReturn(space);

    assertThrows(IllegalAccessException.class, () -> spaceWebNotificationService.countUnreadActivitiesBySpace(username, spaceId));

    when(spaceService.canViewSpace(space, username)).thenReturn(true);
    long result = spaceWebNotificationService.countUnreadActivitiesBySpace(username, spaceId);
    assertEquals(5l, result);
  }

  @Test
  public void testGetUnreadActivityIds() {
    String username = "test";
    Identity identity = mock(Identity.class);
    when(identityManager.getOrCreateUserIdentity(username)).thenReturn(identity);
    when(identity.getId()).thenReturn(String.valueOf(userIdentityId));
    List<String> spaceIds = Collections.singletonList(String.valueOf(spaceId));
    when(spaceService.getMemberSpacesIds(username, 0, -1)).thenReturn(spaceIds);

    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getProperties()).thenReturn(Collections.singletonMap(ACTIVITY_ID_PROP, activityId));
    when(metadataService.getMetadataItemsByMetadataNameAndTypeAndSpaceIds(String.valueOf(userIdentityId),
                                                                          METADATA_TYPE_NAME,
                                                                          spaceIds.stream().map(Long::parseLong).toList(),
                                                                          0,
                                                                          10)).thenReturn(Collections.singletonList(metadataItem));

    List<Long> result = spaceWebNotificationService.getUnreadActivityIds(username, 0, 10);
    assertEquals(Collections.singletonList(Long.parseLong(activityId)), result);
  }

  @Test
  public void testGetUnreadActivityIdsBySpace() throws IllegalAccessException, ObjectNotFoundException {
    List<String> spaceIds = Collections.singletonList(String.valueOf(spaceId));
    MetadataItem metadataItem = mock(MetadataItem.class);
    when(metadataItem.getProperties()).thenReturn(Collections.singletonMap(ACTIVITY_ID_PROP, activityId));
    when(metadataService.getMetadataItemsByMetadataNameAndTypeAndSpaceIds(String.valueOf(userIdentityId),
                                                                          METADATA_TYPE_NAME,
                                                                          spaceIds.stream().map(Long::parseLong).toList(),
                                                                          0,
                                                                          10)).thenReturn(Collections.singletonList(metadataItem));
    String username = "test";
    Identity identity = mock(Identity.class);
    when(identityManager.getOrCreateUserIdentity(username)).thenReturn(identity);
    when(identity.getId()).thenReturn(String.valueOf(userIdentityId));
    
    assertThrows(ObjectNotFoundException.class, () -> spaceWebNotificationService.getUnreadActivityIdsBySpace(username, spaceId, 0, 10));
    
    Space space = mock(Space.class);
    when(spaceService.getSpaceById(String.valueOf(spaceId))).thenReturn(space);

    assertThrows(IllegalAccessException.class, () -> spaceWebNotificationService.getUnreadActivityIdsBySpace(username, spaceId, 0, 10));
    
    when(spaceService.canViewSpace(space, username)).thenReturn(true);
    List<Long> result = spaceWebNotificationService.getUnreadActivityIdsBySpace(username, spaceId, 0, 10);
    assertEquals(Collections.singletonList(Long.parseLong(activityId)), result);
  }

  @Test
  public void testCountUnreadItemsBySpace() throws Exception {
    List<String> spaceIds = new ArrayList<>();

    Identity rootIdentity = new Identity();
    rootIdentity.setId("1");
    rootIdentity.setProviderId("organization");
    rootIdentity.setRemoteId("root");

    when(identityManager.getOrCreateUserIdentity("root")).thenReturn(rootIdentity);

    Space space = new Space();
    space.setId("1");
    spaceService.addMember(space, rootIdentity.getRemoteId());
    spaceIds = spaceService.getMemberSpacesIds("root", 0, -1);
    List<Long> spacesId = spaceIds.stream().map(e -> Long.parseLong(e)).collect(Collectors.toList());
    Map<Long, Long> expectedResult = Collections.singletonMap(Long.parseLong(space.getId()), 5l);

    when(metadataService.countMetadataItemsByMetadataTypeAndSpacesIdAndCreatorId(METADATA_TYPE_NAME,
                                                                                 Long.parseLong(rootIdentity.getId()),
                                                                                 spacesId)).thenReturn(expectedResult);

    Map<Long, Long> result = spaceWebNotificationService.countUnreadItemsBySpace(rootIdentity.getRemoteId());
    assertEquals(expectedResult, result);

  }

  @Test
  public void testMarkAsRead() throws Exception {
    assertThrows(IllegalArgumentException.class, () -> spaceWebNotificationService.markAsRead(null));

    SpaceWebNotificationItem spaceWebNotificationItem = new SpaceWebNotificationItem(METADATA_OBJECT_TYPE,
                                                                                     activityId,
                                                                                     userIdentityId,
                                                                                     spaceId);

    MetadataKey metadataKey = new MetadataKey(METADATA_TYPE_NAME, String.valueOf(userIdentityId), userIdentityId);
    MetadataObject metadataObject = new MetadataObject(METADATA_OBJECT_TYPE,
                                                       activityId,
                                                       null,
                                                       spaceId);
    Metadata metadata = newMetadata();
    long metadataItemId = 5l;
    when(metadataService.getMetadataItemsByMetadataAndObject(metadataKey,
                                                             metadataObject)).thenReturn(Arrays.asList(new MetadataItem(metadataItemId, metadata, metadataObject, userIdentityId, System.currentTimeMillis(), null)));

    spaceWebNotificationService = new SpaceWebNotificationServiceImpl(getContainer(),
                                                                      metadataService,
                                                                      pluginSettingService,
                                                                      listenerService,
                                                                      identityManager,
                                                                      spaceService);

    assertThrows(IllegalArgumentException.class, () -> spaceWebNotificationService.markAsRead(null));
    assertThrows(IllegalArgumentException.class, // NOSONAR
                 () -> spaceWebNotificationService.markAsRead(new SpaceWebNotificationItem(null,
                                                                                           "itemId",
                                                                                           userIdentityId,
                                                                                           spaceId)));
    assertThrows(IllegalArgumentException.class, // NOSONAR
                 () -> spaceWebNotificationService.markAsRead(new SpaceWebNotificationItem("appName",
                                                                                           null,
                                                                                           userIdentityId,
                                                                                           spaceId)));
    assertThrows(IllegalArgumentException.class, // NOSONAR
                 () -> spaceWebNotificationService.markAsRead(new SpaceWebNotificationItem("appName",
                                                                                           "itemId",
                                                                                           0,
                                                                                           spaceId)));
    assertThrows(IllegalArgumentException.class, // NOSONAR
                 () -> spaceWebNotificationService.markAsRead(new SpaceWebNotificationItem("appName",
                                                                                           "itemId",
                                                                                           userIdentityId,
                                                                                           0)));

    spaceWebNotificationService.markAsRead(spaceWebNotificationItem);

    verify(metadataService, times(1)).deleteMetadataItem(metadataItemId, true);
    verify(listenerService, times(1)).broadcast(NOTIFICATION_READ_EVENT_NAME, spaceWebNotificationItem, userIdentityId);

  }

  /**
   * Regression pin (EXO-89999): the unread item of a content-backed activity
   * (news) is stored on the content object the activity redirects to, while
   * the browser marks the activity as read. Both items must be deleted
   * before the single {@link #NOTIFICATION_READ_EVENT_NAME} broadcast, so
   * that the sidebar counter refetched on the event is already consistent.
   */
  @Test
  public void testMarkAsReadDeletesRedirectedContentItemBeforeBroadcast() throws Exception {
    String newsId = "42";
    ExoSocialActivity activity = mock(ExoSocialActivity.class);
    when(activity.hasSpecificMetadataObject()).thenReturn(true);
    when(activity.getMetadataObjectType()).thenReturn("news");
    when(activity.getMetadataObjectId()).thenReturn(newsId);
    ActivityManager activityManager = mock(ActivityManager.class);
    when(activityManager.getActivity(activityId)).thenReturn(activity);

    MetadataKey metadataKey = new MetadataKey(METADATA_TYPE_NAME, String.valueOf(userIdentityId), userIdentityId);
    MetadataObject newsMetadataObject = new MetadataObject("news", newsId, null, spaceId);
    long newsItemId = 7l;
    when(metadataService.getMetadataItemsByMetadataAndObject(metadataKey,
                                                             newsMetadataObject)).thenReturn(Arrays.asList(new MetadataItem(newsItemId,
                                                                                                                            newMetadata(),
                                                                                                                            newsMetadataObject,
                                                                                                                            userIdentityId,
                                                                                                                            System.currentTimeMillis(),
                                                                                                                            null)));
    spaceWebNotificationService = newServiceWithActivityManager(activityManager);
    SpaceWebNotificationItem spaceWebNotificationItem = new SpaceWebNotificationItem(METADATA_OBJECT_TYPE,
                                                                                     activityId,
                                                                                     userIdentityId,
                                                                                     spaceId);

    spaceWebNotificationService.markAsRead(spaceWebNotificationItem);

    InOrder inOrder = inOrder(metadataService, listenerService);
    inOrder.verify(metadataService).deleteMetadataItem(newsItemId, true);
    inOrder.verify(listenerService).broadcast(NOTIFICATION_READ_EVENT_NAME, spaceWebNotificationItem, userIdentityId);
    verify(listenerService, times(1)).broadcast(eq(NOTIFICATION_READ_EVENT_NAME), any(), any());
  }

  @Test
  public void testMarkAsReadOfPlainActivityDoesNotRedirect() throws Exception {
    ExoSocialActivity activity = mock(ExoSocialActivity.class);
    when(activity.hasSpecificMetadataObject()).thenReturn(false);
    ActivityManager activityManager = mock(ActivityManager.class);
    when(activityManager.getActivity(activityId)).thenReturn(activity);
    spaceWebNotificationService = newServiceWithActivityManager(activityManager);
    SpaceWebNotificationItem spaceWebNotificationItem = new SpaceWebNotificationItem(METADATA_OBJECT_TYPE,
                                                                                     activityId,
                                                                                     userIdentityId,
                                                                                     spaceId);

    spaceWebNotificationService.markAsRead(spaceWebNotificationItem);

    verify(metadataService, times(1)).getMetadataItemsByMetadataAndObject(any(), any());
    verify(listenerService, times(1)).broadcast(NOTIFICATION_READ_EVENT_NAME, spaceWebNotificationItem, userIdentityId);
  }

  @Test
  public void testMarkAsReadOfNonActivityItemDoesNotResolveActivity() throws Exception {
    ActivityManager activityManager = mock(ActivityManager.class);
    spaceWebNotificationService = newServiceWithActivityManager(activityManager);
    SpaceWebNotificationItem spaceWebNotificationItem = new SpaceWebNotificationItem("news",
                                                                                     "42",
                                                                                     userIdentityId,
                                                                                     spaceId);

    spaceWebNotificationService.markAsRead(spaceWebNotificationItem);

    verifyNoInteractions(activityManager);
    verify(listenerService, times(1)).broadcast(NOTIFICATION_READ_EVENT_NAME, spaceWebNotificationItem, userIdentityId);
  }

  private SpaceWebNotificationServiceImpl newServiceWithActivityManager(ActivityManager activityManager) {
    return new SpaceWebNotificationServiceImpl(getContainer(),
                                               metadataService,
                                               pluginSettingService,
                                               listenerService,
                                               identityManager,
                                               spaceService) {
      @Override
      protected ActivityManager getActivityManager() {
        return activityManager;
      }
    };
  }

}
