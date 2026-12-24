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
package org.exoplatform.social.core.manager;

import static org.exoplatform.social.core.jpa.test.AbstractCoreTest.waitForNextMillisecond;
import static org.junit.Assert.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.reflect.FieldUtils;
import org.mockito.Mockito;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.commons.utils.PropertyManager;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.container.xml.ValuesParam;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.common.RealtimeListAccess;
import org.exoplatform.social.core.ActivityTypePlugin;
import org.exoplatform.social.core.BaseActivityProcessorPlugin;
import org.exoplatform.social.core.activity.ActivityFilter;
import org.exoplatform.social.core.activity.ActivityLifeCycleEvent;
import org.exoplatform.social.core.activity.ActivityListenerPlugin;
import org.exoplatform.social.core.activity.ActivityStreamType;
import org.exoplatform.social.core.activity.ActivitySystemTypePlugin;
import org.exoplatform.social.core.activity.model.ActivityShareAction;
import org.exoplatform.social.core.activity.model.ActivityStream;
import org.exoplatform.social.core.activity.model.ActivityStreamImpl;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.application.RelationshipPublisher;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.jpa.search.ProfileSearchConnector;
import org.exoplatform.social.core.plugin.ActivityFavoriteACLPlugin;
import org.exoplatform.social.core.jpa.storage.RDBMSIdentityStorageImpl;
import org.exoplatform.social.core.jpa.storage.SpaceStorage;
import org.exoplatform.social.core.jpa.storage.dao.ActivityDAO;
import org.exoplatform.social.core.jpa.storage.entity.ActivityEntity;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.relationship.model.Relationship;
import org.exoplatform.social.core.relationship.model.Relationship.Type;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.storage.ActivityStorageException;
import org.exoplatform.social.core.storage.api.ActivityStorage;
import org.exoplatform.social.core.storage.cache.CachedActivityStorage;
import org.exoplatform.social.core.storage.cache.CachedIdentityStorage;
import org.exoplatform.social.core.storage.cache.SocialStorageCacheService;
import org.exoplatform.social.core.test.AbstractCoreTest;
import org.exoplatform.social.core.utils.MentionUtils;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.social.metadata.favorite.model.Favorite;

import io.meeds.portal.permlink.service.PermanentLinkService;
import io.meeds.social.activity.listener.ActivitySharedActionsListener;
import io.meeds.social.activity.plugin.ActivityCategoryPlugin;
import io.meeds.social.category.listener.CategoryLinkModifiedListener;
import io.meeds.social.category.model.CategoryObject;
import io.meeds.social.category.service.CategoryLinkService;
import io.meeds.social.space.plugin.SpacePermanentLinkPlugin;

import lombok.SneakyThrows;

public class ActivityManagerTest extends AbstractCoreTest {

  private static final Log        LOG               = ExoLogger.getLogger(ActivityManagerTest.class);

  private SpaceStorage            spaceStorage;

  private ActivityManager         activityManager;

  private RelationshipManager     relationshipManager;

  private ActivityStorage         activityStorage;

  private UserACL                 userACL;

  private ProfileSearchConnector  mockProfileSearch = Mockito.mock(ProfileSearchConnector.class);

  private Identity                rootIdentity;

  private Identity                johnIdentity;

  private Identity                maryIdentity;

  private Identity                demoIdentity;

  private Identity                ghostIdentity;

  private Identity                raulIdentity;

  private Identity                jamesIdentity;

  private Identity                paulIdentity;

  private Identity                jameIdentity;

  @Override
  public void setUp() throws Exception {
    super.setUp();

    identityManager = getContainer().getComponentInstanceOfType(IdentityManager.class);
    activityManager = getContainer().getComponentInstanceOfType(ActivityManager.class);
    relationshipManager = getContainer().getComponentInstanceOfType(RelationshipManager.class);
    activityStorage = getContainer().getComponentInstanceOfType(ActivityStorage.class);
    userACL = getContainer().getComponentInstanceOfType(UserACL.class);
    spaceService = getContainer().getComponentInstanceOfType(SpaceService.class);
    spaceStorage = getService(SpaceStorage.class);
    CachedIdentityStorage identityStorage = getService(CachedIdentityStorage.class);
    ((RDBMSIdentityStorageImpl) identityStorage.getStorage()).setProfileSearchConnector(mockProfileSearch);

    rootIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "root");
    johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    maryIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "mary");
    demoIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "demo");
    ghostIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "ghost");
    raulIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "raul");
    jamesIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "james");
    paulIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "paul");

    rootIdentity = createIdentity("root");
    johnIdentity = createIdentity("john");
    maryIdentity = createIdentity("mary");
    demoIdentity = createIdentity("demo");
    ghostIdentity = createIdentity("ghost");
    raulIdentity = createIdentity("raul");
    jameIdentity = createIdentity("jame");
    paulIdentity = createIdentity("paul");

    PropertyManager.setProperty("exo.activity-type.cs-calendar:spaces.enabled", "false");
    PropertyManager.setProperty("exo.activity-type.MY_ACTIVITY.enabled", "false");
    ((ActivityManagerImpl) activityManager).initActivityTypes();
  }

  /**
   * Test
   * {@link ActivityManager#saveActivityNoReturn(Identity, ExoSocialActivity)}
   */
  public void testSaveActivityNoReturn() {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    // test for reserving order of map values for i18n activity
    Map<String, String> templateParams = new LinkedHashMap<String, String>();
    templateParams.put("key1", "value 1");
    templateParams.put("key2", "value 2");
    templateParams.put("key3", "value 3");
    activity.setTemplateParams(templateParams);
    activity.setTitle(activityTitle);
    activity.setUserId(userId);

    //
    activity.isHidden(false);
    activity.isLocked(true);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());
    Map<String, String> gotTemplateParams = activity.getTemplateParams();
    List<String> values = new ArrayList<>(gotTemplateParams.values());
    assertEquals("value 1", values.get(0));
    assertEquals("value 2", values.get(1));
    assertEquals("value 3", values.get(2));

    //
    assertTrue(activity.isLocked());
    assertFalse(activity.isHidden());
  }

  /**
   * Test {@link ActivityManager#saveActivityNoReturn(ExoSocialActivity)}
   */
  public void testSaveActivitiesNoReturnNotStreamOwner() {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());
  }

  public void testShouldNotEditActivityWhenHasJoinedComment() throws Exception {
    // Given
    org.exoplatform.services.security.Identity identity = new org.exoplatform.services.security.Identity("root");
    String activityTitle = "activity title";
    String userId = rootIdentity.getId();
    ExoSocialActivity activity = createActivity();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(activity);
    activity = activityManager.getActivity(activity.getId());
    ExoSocialActivity comment = createComment(activity, "exosocial:spaces", "has_joined");

    // When
    boolean isEditable = activityManager.isActivityEditable(comment, identity);

    // Then
    assertFalse(isEditable);

    // Finally
    activityManager.deleteComment(activity, comment);
    activityManager.deleteActivity(activity);
  }

  public void testShouldNotEditActivityWhenSpaceDescriptionEditedComment() throws Exception {
    // Given
    org.exoplatform.services.security.Identity identity = new org.exoplatform.services.security.Identity("root");
    String activityTitle = "activity title";
    String userId = rootIdentity.getId();
    ExoSocialActivity activity = createActivity();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(activity);
    activity = activityManager.getActivity(activity.getId());
    ExoSocialActivity comment = createComment(activity, "exosocial:spaces", "space_description_edited");

    // When
    boolean isEditable = activityManager.isActivityEditable(comment, identity);

    // Then
    assertFalse(isEditable);

    // Finally
    activityManager.deleteComment(activity, comment);
    activityManager.deleteActivity(activity);
  }

  public void testShouldEditActivityWhenPostComment() throws Exception {
    // Given
    org.exoplatform.services.security.Identity identity = new org.exoplatform.services.security.Identity("root");
    String activityTitle = "activity title";
    String userId = rootIdentity.getId();
    ExoSocialActivity activity = createActivity();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(activity);
    activity = activityManager.getActivity(activity.getId());
    ExoSocialActivity comment = createComment(activity, "exosocial:spaces", "text comment");

    // When
    boolean isEditable = activityManager.isActivityEditable(comment, identity);

    // Then
    assertTrue(isEditable);

    // Finally
    activityManager.deleteComment(activity, comment);
    activityManager.deleteActivity(activity);
  }

  public void testShouldNotEditActivityWhenWikiSpacePostedComment() throws Exception {
    // Given
    org.exoplatform.services.security.Identity identity = new org.exoplatform.services.security.Identity("root");
    String activityTitle = "activity title";
    String userId = rootIdentity.getId();
    ExoSocialActivity activity = createActivity();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(activity);
    activity = activityManager.getActivity(activity.getId());

    InitParams params = new InitParams();
    ValuesParam param = new ValuesParam();
    param.setName(ActivitySystemTypePlugin.SYSTEM_TYPES_PARAM);
    param.setValues(Collections.singletonList("ks-wiki:spaces"));
    params.addParameter(param);
    ActivitySystemTypePlugin plugin = new ActivitySystemTypePlugin(params);
    activityManager.addSystemActivityDefinition(plugin);

    ExoSocialActivity comment = createComment(activity, "ks-wiki:spaces", "text comment");

    // When
    boolean isEditable = activityManager.isActivityEditable(comment, identity);

    // Then
    assertFalse(isEditable);

    // Finally
    activityManager.deleteComment(activity, comment);
    activityManager.deleteActivity(activity);
  }

  public void testCanPostOnStream() throws Exception {
    org.exoplatform.services.security.Identity rootACLIdentity = new org.exoplatform.services.security.Identity("root");
    org.exoplatform.services.security.Identity johnACLIdentity = new org.exoplatform.services.security.Identity("john",
                                                                                                                Collections.singleton(new MembershipEntry("/platform/administrators",
                                                                                                                                                          "*")));
    org.exoplatform.services.security.Identity demoACLIdentity = new org.exoplatform.services.security.Identity("demo");
    org.exoplatform.services.security.Identity jamesACLIdentity = new org.exoplatform.services.security.Identity("james");
    org.exoplatform.services.security.Identity maryACLIdentity = new org.exoplatform.services.security.Identity("mary");

    ConversationState.setCurrent(new ConversationState(demoACLIdentity));

    InitParams params = new InitParams();
    ValueParam param = new ValueParam();
    param.setName(ActivityManagerImpl.ENABLE_USER_COMPOSER);
    params.addParameter(param);

    param.setValue("false");
    ActivityManager activityManager = new ActivityManagerImpl(activityStorage, identityManager, spaceService, userACL, params);
    assertFalse(activityManager.isEnableUserComposer());

    // User can't post on his own stream
    assertFalse(activityManager.canPostActivityInStream(demoACLIdentity, demoIdentity));
    // super user can't post his own stream
    assertFalse(activityManager.canPostActivityInStream(rootACLIdentity, rootIdentity));
    // super user can't post on stream of others
    assertFalse(activityManager.canPostActivityInStream(rootACLIdentity, demoIdentity));

    param.setValue("true");
    activityManager = new ActivityManagerImpl(activityStorage, identityManager, spaceService, userACL, params);
    assertTrue(activityManager.isEnableUserComposer());

    // User can't post on his own stream
    assertTrue(activityManager.canPostActivityInStream(demoACLIdentity, demoIdentity));
    // super user can't post on others stream
    assertFalse(activityManager.canPostActivityInStream(rootACLIdentity, demoIdentity));

    Space space = createSpace("spaceTest", "demo", "james");

    Identity spaceIdentity = new Identity(SpaceIdentityProvider.NAME, space.getPrettyName());
    // Super Manager can redact
    assertTrue(activityManager.canPostActivityInStream(rootACLIdentity, spaceIdentity));
    // Platform Manager can redact
    assertTrue(activityManager.canPostActivityInStream(johnACLIdentity, spaceIdentity));
    // Space Manager can redact
    assertTrue(activityManager.canPostActivityInStream(demoACLIdentity, spaceIdentity));
    // Member can redact
    assertTrue(activityManager.canPostActivityInStream(jamesACLIdentity, spaceIdentity));
    // Outside space can't redact
    assertFalse(activityManager.canPostActivityInStream(maryACLIdentity, spaceIdentity));

    space.setMembers(new String[] { "demo", "james", "mary" });
    space.setRedactors(new String[] { "james" });
    spaceService.updateSpace(space);

    // Super Manager can redact
    assertTrue(activityManager.canPostActivityInStream(rootACLIdentity, spaceIdentity));
    // Platform Manager can redact
    assertTrue(activityManager.canPostActivityInStream(johnACLIdentity, spaceIdentity));
    // Space Manager can redact
    assertTrue(activityManager.canPostActivityInStream(demoACLIdentity, spaceIdentity));
    // Redactor can redact
    assertTrue(activityManager.canPostActivityInStream(jamesACLIdentity, spaceIdentity));
    // space member can't redact
    assertFalse(activityManager.canPostActivityInStream(maryACLIdentity, spaceIdentity));
  }

  public void testShareActivity() throws Exception { // NOSONAR
    Space originalSpace = createSpace("OriginalSpace", "john", "john", "demo");
    ExoSocialActivity originalActivity = new ExoSocialActivityImpl();
    originalActivity.setTitle("Test original Activity");
    originalActivity.setUserId(johnIdentity.getId());

    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(originalSpace.getPrettyName());
    activityManager.saveActivityNoReturn(spaceIdentity, originalActivity);

    originalActivity = activityManager.getActivity(originalActivity.getId());
    assertTrue(CollectionUtils.isEmpty(originalActivity.getShareActions()));

    Space targetSpace = createSpace("TargetSpace", "james", "demo");
    String shareMessage = "share Message";
    String type = "sharedActivityTest"; // No matter, will be removed from API
                                        // anyway

    org.exoplatform.services.security.Identity johnSecurityIdentity = new org.exoplatform.services.security.Identity("john");
    org.exoplatform.services.security.Identity demoSecurityIdentity = new org.exoplatform.services.security.Identity("demo");
    org.exoplatform.services.security.Identity jamesSecurityIdentity = new org.exoplatform.services.security.Identity("james");
    org.exoplatform.services.security.Identity marySecurityIdentity = new org.exoplatform.services.security.Identity("mary");

    ExoSocialActivity shareActivityTemplate = new ExoSocialActivityImpl();
    shareActivityTemplate.setTitle(shareMessage);
    shareActivityTemplate.setType(type);
    try {
      activityManager.shareActivity(shareActivityTemplate,
                                    originalActivity.getId(),
                                    Arrays.asList(targetSpace.getPrettyName()),
                                    marySecurityIdentity);
      fail("Mary is not member of target space");
    } catch (IllegalAccessException e) {
      // Expected
    }

    try {
      activityManager.shareActivity(shareActivityTemplate,
                                    "25556",
                                    Arrays.asList(targetSpace.getPrettyName()),
                                    demoSecurityIdentity);
      fail("Activity id shouldn't be found");
    } catch (ObjectNotFoundException e) {
      // Expected
    }

    try {
      activityManager.shareActivity(shareActivityTemplate,
                                    originalActivity.getId(),
                                    Arrays.asList(targetSpace.getPrettyName()),
                                    jamesSecurityIdentity);
      fail("James shouldn't be able to access original activity");
    } catch (IllegalAccessException e) {
      // Expected
    }

    try {
      activityManager.shareActivity(shareActivityTemplate,
                                    originalActivity.getId(),
                                    Arrays.asList("5496632"),
                                    demoSecurityIdentity);
      fail("Fake space pretty name shouldn't be found");
    } catch (ObjectNotFoundException e) {
      // Expected
    }

    try {
      activityManager.shareActivity(shareActivityTemplate,
                                    originalActivity.getId(),
                                    Arrays.asList("5496632"),
                                    demoSecurityIdentity);
      fail("Fake space pretty name shouldn't be found");
    } catch (ObjectNotFoundException e) {
      // Expected
    }

    try {
      activityManager.shareActivity(shareActivityTemplate,
                                    null,
                                    Arrays.asList("5496632"),
                                    demoSecurityIdentity);
      fail("Activity id should be mandatory");
    } catch (IllegalArgumentException e) {
      // Expected
    }

    try {
      activityManager.shareActivity(shareActivityTemplate,
                                    originalActivity.getId(),
                                    new ArrayList<>(),
                                    demoSecurityIdentity);
      fail("Spaces should be mandatory");
    } catch (IllegalArgumentException e) {
      // Expected
    }

    try {
      activityManager.shareActivity(shareActivityTemplate,
                                    originalActivity.getId(),
                                    Arrays.asList("5496632"),
                                    null);
      fail("User identity is mandatory");
    } catch (IllegalAccessException e) {
      // Expected
    }

    originalActivity = activityManager.getActivity(originalActivity.getId());
    assertTrue(CollectionUtils.isEmpty(originalActivity.getShareActions()));

    List<ExoSocialActivity> sharedActivities = activityManager.shareActivity(shareActivityTemplate,
                                                                             originalActivity.getId(),
                                                                             Arrays.asList(targetSpace.getPrettyName()),
                                                                             demoSecurityIdentity);
    assertNotNull(sharedActivities);
    assertEquals(1, sharedActivities.size());

    ExoSocialActivity sharedactivity = sharedActivities.get(0);
    assertNotNull(sharedactivity);
    assertNotNull(sharedactivity.getId());
    assertNotNull(sharedactivity.getTitle());
    assertEquals(type, sharedactivity.getType());
    assertEquals(shareMessage, sharedactivity.getTitle());
    assertEquals(targetSpace.getPrettyName(), sharedactivity.getStreamOwner());
    assertNotNull(sharedactivity.getTemplateParams());
    assertEquals(originalActivity.getId(), sharedactivity.getTemplateParams().get(ActivityManager.SHARED_ACTIVITY_ID_PARAM));

    // Verify again from storage
    sharedactivity = activityManager.getActivity(sharedactivity.getId());
    assertNotNull(sharedactivity.getTitle());
    assertEquals(type, sharedactivity.getType());
    assertEquals(shareMessage, sharedactivity.getTitle());
    assertEquals(targetSpace.getPrettyName(), sharedactivity.getStreamOwner());
    assertNotNull(sharedactivity.getTemplateParams());
    assertEquals(originalActivity.getId(), sharedactivity.getTemplateParams().get(ActivityManager.SHARED_ACTIVITY_ID_PARAM));

    originalActivity = activityManager.getActivity(originalActivity.getId());
    Set<ActivityShareAction> shareActions = originalActivity.getShareActions();

    assertTrue(CollectionUtils.isNotEmpty(shareActions));
    assertEquals(1, shareActions.size());
    ActivityShareAction shareAction = shareActions.iterator().next();
    assertEquals(originalActivity.getId(), String.valueOf(shareAction.getActivityId()));
    assertEquals(demoIdentity.getId(), String.valueOf(shareAction.getUserIdentityId()));
    assertEquals(shareMessage, String.valueOf(shareAction.getMessage()));
    assertNotNull(shareAction.getSharedActivityIds());
    assertEquals(1, shareAction.getSharedActivityIds().size());
    assertEquals(sharedactivity.getId(), String.valueOf(shareAction.getSharedActivityIds().iterator().next()));
    assertNotNull(shareAction.getSpaceIds());
    assertEquals(1, shareAction.getSpaceIds().size());
    assertEquals(targetSpace.getId(), String.valueOf(shareAction.getSpaceIds().iterator().next()));

    sharedActivities = activityManager.shareActivity(null,
                                                     originalActivity.getId(),
                                                     Arrays.asList(targetSpace.getPrettyName()),
                                                     demoSecurityIdentity);
    assertNotNull(sharedActivities);
    assertEquals(1, sharedActivities.size());

    spaceService.updateSpace(targetSpace);
    spaceService.addRedactor(targetSpace, "james");

    try {
      activityManager.shareActivity(shareActivityTemplate,
                                    originalActivity.getId(),
                                    Arrays.asList(targetSpace.getPrettyName()),
                                    demoSecurityIdentity);
      fail("Demo is not redactor of target space anymore");
    } catch (IllegalAccessException e) {
      // Expected
    }

    targetSpace.setRedactors(new String[] { "james", "demo" });
    spaceService.updateSpace(targetSpace);

    sharedActivities = activityManager.shareActivity(null,
                                                     originalActivity.getId(),
                                                     Arrays.asList(targetSpace.getPrettyName()),
                                                     demoSecurityIdentity);
    assertNotNull(sharedActivities);
    assertEquals(1, sharedActivities.size());
  }

  /**
   * Test {@link ActivityManager#getActivity(String)}
   */
  public void testGetActivity() {
    String activityTitle = "title";
    String userId = rootIdentity.getId();

    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);

    activityManager.saveActivityNoReturn(rootIdentity, activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());
  }

  /**
   * Tests {@link ActivityManager#getParentActivity(ExoSocialActivity)}.
   */
  public void testGetParentActivities() {
    populateActivityMass(demoIdentity, 1);
    RealtimeListAccess<ExoSocialActivity> activitiesWithListAccess = activityManager.getActivitiesWithListAccess(demoIdentity);
    assertNotNull(activitiesWithListAccess);
    assertTrue(activitiesWithListAccess.getSize() > 0);

    ExoSocialActivity demoActivity = activitiesWithListAccess.load(0, 1)[0];
    assertNotNull("demoActivity must be false", demoActivity);
    assertNull(activityManager.getParentActivity(demoActivity));

    // comment
    ExoSocialActivityImpl comment = new ExoSocialActivityImpl();
    comment.setTitle("comment");
    comment.setUserId(demoIdentity.getId());
    activityManager.saveComment(demoActivity, comment);
    ExoSocialActivity gotComment = activityManager.getCommentsWithListAccess(demoActivity).load(0, 1)[0];
    assertNotNull("gotComment must not be null", gotComment);
    ExoSocialActivity parentActivity = activityManager.getParentActivity(gotComment);
    assertNotNull("parentActivity must not be null", parentActivity);
    assertEquals("parentActivity.getId() must return: " + demoActivity.getId(),
                 demoActivity.getId(),
                 parentActivity.getId());
    assertEquals("parentActivity.getTitle() must return: " + demoActivity.getTitle(),
                 demoActivity.getTitle(),
                 parentActivity.getTitle());
    assertEquals("parentActivity.getUserId() must return: " + demoActivity.getUserId(),
                 demoActivity.getUserId(),
                 parentActivity.getUserId());
  }

  /**
   * Test {@link ActivityManager#updateActivity(ExoSocialActivity)}
   */
  public void testUpdateActivities() {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());

    String newTitle = "new activity title";
    activity.setTitle(newTitle);
    activityManager.updateActivity(activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + newTitle, newTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());
  }

  /**
   * {@link ActivityManager#deleteActivity(org.exoplatform.social.core.activity.model.ExoSocialActivity)}
   */
  public void testDeleteActivities() {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = activityManager.getActivity(activity.getId());

    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());

    activityManager.deleteActivity(activity);
  }

  /**
   * Test {@link ActivityManager#deleteActivity(String)}
   */
  public void testDeleteActivitiesWithId() {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = activityManager.getActivity(activity.getId());

    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());

    activityManager.deleteActivity(activity.getId());
  }

  /**
   * Test {@link ActivityManager#hideActivity(String)}
   */
  public void testHideActivity() {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = activityManager.getActivity(activity.getId());

    assertNotNull("activity must not be null", activity);

    RealtimeListAccess<ExoSocialActivity> activities = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals(1, activities.getSize());

    activityManager.hideActivity(activity.getId());

    activities = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals(0, activities.getSize());

    activity = activityManager.getActivity(activity.getId());
    assertNotNull("Should be able to access activity even when hidden", activity);
  }

  /**
   * Test {@link ActivityManager#saveActivityNoReturn(Identity, ExoSocialActivity)}
   * with a publication start time
   */
  public void testScheduleActivity() {
    long publicationStartTime = System.currentTimeMillis() + 3600000l;
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("scheduled activity");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(publicationStartTime);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull(activity);
    assertTrue("Scheduled activity must stay hidden until publication", activity.isHidden());
    assertEquals(Long.valueOf(publicationStartTime), activity.getPublicationStartTime());

    RealtimeListAccess<ExoSocialActivity> activities = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals("Scheduled activity mustn't be displayed in stream", 0, activities.getSize());

    List<String> scheduledActivityIds = activityManager.getScheduledActivityIds(publicationStartTime + 60000l, 0, 10);
    assertTrue("Scheduled activity must be returned as due for publication",
               scheduledActivityIds.contains(activity.getId()));
  }

  /**
   * Test {@link ActivityManager#saveActivityNoReturn(Identity, ExoSocialActivity)}
   * with a publication start time in the past
   */
  public void testScheduleActivityInPastNotAllowed() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("scheduled activity");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(System.currentTimeMillis() - 60000l);

    assertThrows(IllegalArgumentException.class, () -> activityManager.saveActivityNoReturn(johnIdentity, activity));
  }

  /**
   * Test {@link ActivityManager#publishScheduledActivity(String)}
   */
  public void testPublishScheduledActivity() {
    long publicationStartTime = System.currentTimeMillis() + 3600000l;
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("scheduled activity");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(publicationStartTime);
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    String activityId = activity.getId();

    ExoSocialActivity publishedActivity = activityManager.publishScheduledActivity(activityId);
    assertNotNull(publishedActivity);
    assertFalse("Published activity mustn't be hidden anymore", publishedActivity.isHidden());
    assertNull("Published activity mustn't have a publication start time anymore",
               publishedActivity.getPublicationStartTime());
    assertTrue("Published activity posted time must be the publication time",
               publishedActivity.getPostedTime() >= publicationStartTime - 3600000l);

    RealtimeListAccess<ExoSocialActivity> activities = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals("Published activity must be displayed in stream", 1, activities.getSize());

    assertNull("Publishing an already published activity must have no effect",
               activityManager.publishScheduledActivity(activityId));
  }

  /**
   * Test {@link ActivityManager#updateActivity(ExoSocialActivity, boolean)}
   * on a still scheduled activity: content update keeping the schedule and
   * reschedule to another future publication start time
   */
  public void testRescheduleActivity() {
    long publicationStartTime = System.currentTimeMillis() + 3600000l;
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("scheduled activity");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(publicationStartTime);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    ExoSocialActivity scheduledActivity = activityManager.getActivity(activity.getId());
    scheduledActivity.setTitle("updated scheduled activity");
    activityManager.updateActivity(scheduledActivity, true);
    scheduledActivity = activityManager.getActivity(activity.getId());
    assertEquals("updated scheduled activity", scheduledActivity.getTitle());
    assertEquals("A content update must keep the schedule",
                 Long.valueOf(publicationStartTime),
                 scheduledActivity.getPublicationStartTime());
    assertTrue(scheduledActivity.isHidden());

    long newPublicationStartTime = publicationStartTime + 7200000l;
    scheduledActivity.setPublicationStartTime(newPublicationStartTime);
    activityManager.updateActivity(scheduledActivity, true);
    scheduledActivity = activityManager.getActivity(activity.getId());
    assertEquals("The new future publication start time must be persisted",
                 Long.valueOf(newPublicationStartTime),
                 scheduledActivity.getPublicationStartTime());
    assertTrue("A rescheduled activity must stay hidden until publication", scheduledActivity.isHidden());

    ExoSocialActivity rescheduledActivity = activityManager.getActivity(activity.getId());
    rescheduledActivity.setPublicationStartTime(System.currentTimeMillis() - 60000l);
    assertThrows(IllegalArgumentException.class, () -> activityManager.updateActivity(rescheduledActivity, true));
  }

  /**
   * Test that the creation lifecycle event of a scheduled activity, which
   * triggers the notifications (post activity and mention), is broadcasted
   * exactly once, at publication time, and never before
   */
  public void testScheduledActivityCreationEventBroadcastedAtPublicationOnly() {
    AtomicInteger creationEventCount = new AtomicInteger();
    AtomicBoolean hiddenOnCreationEvent = new AtomicBoolean(true);
    activityManager.addActivityEventListener(new ActivityListenerPlugin() {
      @Override
      public void saveActivity(ActivityLifeCycleEvent event) {
        creationEventCount.incrementAndGet();
        hiddenOnCreationEvent.set(event.getSource().isHidden());
      }
    });

    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("scheduled activity mentioning @mary");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(System.currentTimeMillis() + 3600000l);
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    assertEquals("No creation event, hence no notification, must be broadcasted at scheduling time",
                 0,
                 creationEventCount.get());

    ExoSocialActivity scheduledActivity = activityManager.getActivity(activity.getId());
    scheduledActivity.setTitle("updated scheduled activity mentioning @mary");
    activityManager.updateActivity(scheduledActivity, true);
    assertEquals("No creation event must be broadcasted when editing a still scheduled activity",
                 0,
                 creationEventCount.get());

    activityManager.publishScheduledActivity(activity.getId());
    assertEquals("The creation event must be broadcasted exactly once, at publication time",
                 1,
                 creationEventCount.get());
    assertFalse("The creation event must carry the visible published activity, so that notifications are sent",
                hiddenOnCreationEvent.get());

    assertNull("Publishing an already published activity must have no effect",
               activityManager.publishScheduledActivity(activity.getId()));
    assertEquals("The creation event mustn't be broadcasted twice", 1, creationEventCount.get());
  }

  /**
   * Test {@link ActivityManager#updateActivity(ExoSocialActivity, boolean)}
   * with a publication start time on an already posted activity
   */
  public void testCannotAddPublicationStartTimeToPostedActivity() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("posted activity");
    activity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    ExoSocialActivity postedActivity = activityManager.getActivity(activity.getId());
    postedActivity.setPublicationStartTime(System.currentTimeMillis() + 3600000l);

    assertThrows(IllegalArgumentException.class, () -> activityManager.updateActivity(postedActivity, true));
  }

  /**
   * Test {@link ActivityManager#isActivityDeletable(ExoSocialActivity, org.exoplatform.services.security.Identity)}
   * on a scheduled activity which isn't removable once published, like a
   * kudos one: its poster can cancel the scheduling by deleting it until
   * its publication
   */
  public void testCancelScheduledNotRemovableActivity() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("scheduled not removable activity");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(System.currentTimeMillis() + 3600000l);
    Map<String, String> templateParams = new HashMap<>();
    templateParams.put(ActivityManagerImpl.REMOVABLE, "false");
    activity.setTemplateParams(templateParams);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    org.exoplatform.services.security.Identity johnSecurityIdentity = new org.exoplatform.services.security.Identity("john");
    org.exoplatform.services.security.Identity marySecurityIdentity = new org.exoplatform.services.security.Identity("mary");
    ExoSocialActivity scheduledActivity = activityManager.getActivity(activity.getId());
    assertTrue("The poster must be able to cancel its scheduled post by deleting it, even when its type isn't removable",
               activityManager.isActivityDeletable(scheduledActivity, johnSecurityIdentity));
    assertFalse("Other users mustn't be able to delete a scheduled post of the poster",
                activityManager.isActivityDeletable(scheduledActivity, marySecurityIdentity));

    ExoSocialActivity publishedActivity = activityManager.publishScheduledActivity(activity.getId());
    assertNotNull(publishedActivity);
    assertFalse("A published not removable activity mustn't be deletable anymore by its poster",
                activityManager.isActivityDeletable(publishedActivity, johnSecurityIdentity));
  }

  /**
   * Test {@link ActivityManager#saveComment(ExoSocialActivity, ExoSocialActivity)}
   * on a scheduled activity
   */
  public void testCannotCommentScheduledActivity() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("scheduled activity");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(System.currentTimeMillis() + 3600000l);
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    ExoSocialActivity scheduledActivity = activityManager.getActivity(activity.getId());

    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("comment");
    comment.setUserId(maryIdentity.getId());

    assertThrows(ActivityStorageException.class, () -> activityManager.saveComment(scheduledActivity, comment));
  }

  /**
   * Test {@link ActivityManager#saveLike(ExoSocialActivity, Identity)}
   * on a scheduled activity
   */
  public void testCannotLikeScheduledActivity() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("scheduled activity");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(System.currentTimeMillis() + 3600000l);
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    ExoSocialActivity scheduledActivity = activityManager.getActivity(activity.getId());

    assertThrows(ActivityStorageException.class, () -> activityManager.saveLike(scheduledActivity, maryIdentity));
  }

  /**
   * Test {@link ActivityManager#shareActivity(ExoSocialActivity, String, List, org.exoplatform.services.security.Identity)}
   * on a scheduled activity
   */
  public void testCannotShareScheduledActivity() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("scheduled activity");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(System.currentTimeMillis() + 3600000l);
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    String activityId = activity.getId();

    Space targetSpace = createSpace("ScheduledShareTargetSpace", "john", "john");
    ExoSocialActivity shareActivityTemplate = new ExoSocialActivityImpl();
    shareActivityTemplate.setTitle("share message");
    org.exoplatform.services.security.Identity johnSecurityIdentity = new org.exoplatform.services.security.Identity("john");

    assertThrows(IllegalAccessException.class,
                 () -> activityManager.shareActivity(shareActivityTemplate,
                                                     activityId,
                                                     Arrays.asList(targetSpace.getPrettyName()),
                                                     johnSecurityIdentity));
  }

  /**
   * Test {@link ActivityFavoriteACLPlugin#canCreateFavorite(org.exoplatform.services.security.Identity, String)}
   * on a scheduled activity
   */
  public void testCannotFavoriteScheduledActivity() {
    ActivityFavoriteACLPlugin favoriteACLPlugin = new ActivityFavoriteACLPlugin(activityManager);
    org.exoplatform.services.security.Identity johnSecurityIdentity = new org.exoplatform.services.security.Identity("john");

    ExoSocialActivity postedActivity = new ExoSocialActivityImpl();
    postedActivity.setTitle("posted activity");
    postedActivity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, postedActivity);
    assertTrue("Favorite must be allowed on a posted activity",
               favoriteACLPlugin.canCreateFavorite(johnSecurityIdentity, postedActivity.getId()));

    ExoSocialActivity scheduledActivity = new ExoSocialActivityImpl();
    scheduledActivity.setTitle("scheduled activity");
    scheduledActivity.setUserId(johnIdentity.getId());
    scheduledActivity.setPublicationStartTime(System.currentTimeMillis() + 3600000l);
    activityManager.saveActivityNoReturn(johnIdentity, scheduledActivity);
    assertFalse("Favorite mustn't be allowed on a scheduled activity which isn't published yet",
                favoriteACLPlugin.canCreateFavorite(johnSecurityIdentity, scheduledActivity.getId()));
  }

  /**
   * Test {@link ActivityManager#getActivitiesByFilterWithListAccess(Identity, ActivityFilter)}
   * with the scheduled activities stream filter
   */
  @SneakyThrows
  public void testScheduledActivitiesStreamFilter() {
    long farthestPublicationStartTime = System.currentTimeMillis() + 7200000l;
    ExoSocialActivity farthestScheduledActivity = new ExoSocialActivityImpl();
    farthestScheduledActivity.setTitle("farthest scheduled activity");
    farthestScheduledActivity.setUserId(johnIdentity.getId());
    farthestScheduledActivity.setPublicationStartTime(farthestPublicationStartTime);
    activityManager.saveActivityNoReturn(johnIdentity, farthestScheduledActivity);

    long closestPublicationStartTime = System.currentTimeMillis() + 3600000l;
    ExoSocialActivity closestScheduledActivity = new ExoSocialActivityImpl();
    closestScheduledActivity.setTitle("closest scheduled activity");
    closestScheduledActivity.setUserId(johnIdentity.getId());
    closestScheduledActivity.setPublicationStartTime(closestPublicationStartTime);
    activityManager.saveActivityNoReturn(johnIdentity, closestScheduledActivity);

    ExoSocialActivity lastCreatedScheduledActivity = new ExoSocialActivityImpl();
    lastCreatedScheduledActivity.setTitle("last created scheduled activity at the same time");
    lastCreatedScheduledActivity.setUserId(johnIdentity.getId());
    lastCreatedScheduledActivity.setPublicationStartTime(closestPublicationStartTime);
    activityManager.saveActivityNoReturn(johnIdentity, lastCreatedScheduledActivity);

    ExoSocialActivity postedActivity = new ExoSocialActivityImpl();
    postedActivity.setTitle("posted activity");
    postedActivity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, postedActivity);

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.SCHEDULED_STREAM);

    RealtimeListAccess<ExoSocialActivity> listAccess = activityManager.getActivitiesByFilterWithListAccess(johnIdentity,
                                                                                                           activityFilter);
    assertEquals("Scheduled stream must list only scheduled activities of the poster", 3, listAccess.getSize());
    List<ExoSocialActivity> activities = listAccess.loadAsList(0, 10);
    assertEquals(3, activities.size());
    assertEquals("Scheduled activities must be ordered from the closest schedule to the farthest one,"
        + " the most recently created one first when scheduled at the same time",
                 lastCreatedScheduledActivity.getId(),
                 activities.get(0).getId());
    assertEquals(Long.valueOf(closestPublicationStartTime), activities.get(0).getPublicationStartTime());
    assertEquals(closestScheduledActivity.getId(), activities.get(1).getId());
    assertEquals(Long.valueOf(farthestPublicationStartTime), activities.get(2).getPublicationStartTime());

    listAccess = activityManager.getActivitiesByFilterWithListAccess(maryIdentity, activityFilter);
    assertEquals("Scheduled activities of other users mustn't be listed", 0, listAccess.getSize());
  }

  /**
   * Test {@link ActivityManager#getActivitiesByFilterWithListAccess(Identity, ActivityFilter)}
   * with the scheduled activities stream filter, as a space content writer
   * (manager, redactor or publisher) who sees the scheduled posts of others
   * in the space and can edit or delete them, while the original author
   * remains the same at publication
   */
  @SneakyThrows
  public void testScheduledActivitiesStreamFilterForSpaceContentWriters() {
    Space space = createSpace("ScheduledContentWritersSpace", "john", "john", "demo", "mary");
    spaceService.addRedactor(space, "demo");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());

    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("space scheduled activity");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(System.currentTimeMillis() + 3600000l);
    activityManager.saveActivityNoReturn(spaceIdentity, activity);
    String activityId = activity.getId();

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.SCHEDULED_STREAM);

    RealtimeListAccess<ExoSocialActivity> listAccess = activityManager.getActivitiesByFilterWithListAccess(johnIdentity,
                                                                                                           activityFilter);
    assertEquals("The poster must see its own scheduled space post", 1, listAccess.getSize());

    listAccess = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals("A space redactor must see the scheduled posts of others in the space", 1, listAccess.getSize());

    listAccess = activityManager.getActivitiesByFilterWithListAccess(maryIdentity, activityFilter);
    assertEquals("A simple space member mustn't see the scheduled posts of others", 0, listAccess.getSize());

    activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.SCHEDULED_STREAM);
    activityFilter.setSpaceIdentityId(Long.parseLong(spaceIdentity.getId()));
    listAccess = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals("A space redactor must see the scheduled posts of others in the space scoped filter",
                 1,
                 listAccess.getSize());
    activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.SCHEDULED_STREAM);
    activityFilter.setSpaceIdentityId(Long.parseLong(spaceIdentity.getId()));
    listAccess = activityManager.getActivitiesByFilterWithListAccess(maryIdentity, activityFilter);
    assertEquals("A simple space member mustn't see the scheduled posts of others in the space scoped filter",
                 0,
                 listAccess.getSize());

    org.exoplatform.services.security.Identity demoSecurityIdentity = new org.exoplatform.services.security.Identity("demo");
    org.exoplatform.services.security.Identity marySecurityIdentity = new org.exoplatform.services.security.Identity("mary");
    ExoSocialActivity scheduledActivity = activityManager.getActivity(activityId);
    assertTrue("A space redactor must be able to edit a scheduled post of others",
               activityManager.isActivityEditable(scheduledActivity, demoSecurityIdentity));
    assertTrue("A space redactor must be able to delete a scheduled post of others",
               activityManager.isActivityDeletable(scheduledActivity, demoSecurityIdentity));
    assertFalse("A simple space member mustn't be able to edit a scheduled post of others",
                activityManager.isActivityEditable(scheduledActivity, marySecurityIdentity));
    assertFalse("A simple space member mustn't be able to delete a scheduled post of others",
                activityManager.isActivityDeletable(scheduledActivity, marySecurityIdentity));

    scheduledActivity.setTitle("space scheduled activity updated by demo");
    activityManager.updateActivity(scheduledActivity, true);

    ExoSocialActivity publishedActivity = activityManager.publishScheduledActivity(activityId);
    assertNotNull(publishedActivity);
    assertEquals("The original author must remain the same after an edition by another content writer",
                 johnIdentity.getId(),
                 publishedActivity.getPosterId());
  }

  /**
   * Test that the categories of a still scheduled activity can be managed:
   * the manage permission follows {@link ActivityManager#isActivityManageable},
   * the category update keeps the scheduling and the categories remain once
   * the activity is published
   */
  public void testUpdateScheduledActivityCategories() {
    Space space = createSpace("ScheduledCategoriesSpace", "john", "john", "demo", "mary");
    spaceService.addRedactor(space, "demo");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());

    long publicationStartTime = System.currentTimeMillis() + 3600000l;
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("scheduled activity with categories");
    activity.setUserId(johnIdentity.getId());
    activity.setPublicationStartTime(publicationStartTime);
    activityManager.saveActivityNoReturn(spaceIdentity, activity);
    String activityId = activity.getId();

    ExoSocialActivity scheduledActivity = activityManager.getActivity(activityId);
    assertTrue("A space redactor must be able to manage the categories of a scheduled post",
               activityManager.isActivityManageable(scheduledActivity,
                                                    new org.exoplatform.services.security.Identity("demo")));
    assertFalse("A simple space member mustn't be able to manage the categories of a scheduled post of others",
                activityManager.isActivityManageable(scheduledActivity,
                                                     new org.exoplatform.services.security.Identity("mary")));

    scheduledActivity.setCategoryIds(Arrays.asList(5l, 6l));
    activityManager.updateActivity(scheduledActivity, true);

    scheduledActivity = activityManager.getActivity(activityId);
    assertEquals(2, CollectionUtils.size(scheduledActivity.getCategoryIds()));
    assertEquals("The category update must keep the schedule",
                 Long.valueOf(publicationStartTime),
                 scheduledActivity.getPublicationStartTime());
    assertTrue("The category update must keep the activity hidden until publication", scheduledActivity.isHidden());

    ExoSocialActivity publishedActivity = activityManager.publishScheduledActivity(activityId);
    assertNotNull(publishedActivity);
    assertEquals("The categories must remain on the published activity",
                 2,
                 CollectionUtils.size(publishedActivity.getCategoryIds()));
  }

  /**
   * Test {@link ActivityManager#pinActivity(String, String)} Test
   * {@link ActivityManager#unpinActivity(String)}
   */
  @SneakyThrows
  public void testPinActivity() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    Space space = createSpace("spaceTestPin", "john");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    activityManager.saveActivityNoReturn(spaceIdentity, activity);

    // when
    activityManager.pinActivity(activity.getId(), johnIdentity.getId());

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setPinned(true);
    activityFilter.setStreamType(ActivityStreamType.USER_STREAM);

    RealtimeListAccess<ExoSocialActivity> activitiesListAccess =
                                                               activityManager.getActivitiesByFilterWithListAccess(johnIdentity,
                                                                                                                   activityFilter);
    List<ExoSocialActivity> activities = activitiesListAccess.loadAsList(0, activitiesListAccess.getSize());
    // then
    assertEquals(1, activities.size());
    assertTrue(activities.get(0).isPinned());

    // when
    activityManager.unpinActivity(activity.getId());

    activitiesListAccess = activityManager.getActivitiesByFilterWithListAccess(johnIdentity, activityFilter);
    activities = activitiesListAccess.loadAsList(0, activitiesListAccess.getSize());
    // then
    assertEquals(0, activities.size());
  }

  /**
   * The same space-stream filter, asked with and then without pinned
   * activities first, must get both orders: the JPQL text is registered once
   * per query name, so the pinned-first ordering has to be part of that name.
   */
  @SneakyThrows
  public void testSpaceStreamOrdersPinnedFirstOnlyWhenAsked() {
    Space space = createSpace("spaceTestPinnedOrder", "john");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    ExoSocialActivity pinnedActivity = new ExoSocialActivityImpl();
    pinnedActivity.setTitle("older pinned activity");
    pinnedActivity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(spaceIdentity, pinnedActivity);
    activityManager.pinActivity(pinnedActivity.getId(), johnIdentity.getId());
    Thread.sleep(10);
    ExoSocialActivity newerActivity = new ExoSocialActivityImpl();
    newerActivity.setTitle("newer activity");
    newerActivity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(spaceIdentity, newerActivity);

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.ALL_STREAM);
    activityFilter.setSpaceIdentityId(Long.parseLong(spaceIdentity.getId()));

    activityFilter.setShowPinned(false);
    assertEquals(List.of(newerActivity.getId(), pinnedActivity.getId()),
                 activityManager.getActivitiesByFilterWithListAccess(johnIdentity, activityFilter).loadIdsAsList(0, 10));

    activityFilter.setShowPinned(true);
    assertEquals(List.of(pinnedActivity.getId(), newerActivity.getId()),
                 activityManager.getActivitiesByFilterWithListAccess(johnIdentity, activityFilter).loadIdsAsList(0, 10));

    activityFilter.setShowPinned(false);
    assertEquals(List.of(newerActivity.getId(), pinnedActivity.getId()),
                 activityManager.getActivitiesByFilterWithListAccess(johnIdentity, activityFilter).loadIdsAsList(0, 10));
  }

  @SneakyThrows
  public void testLoadSpaceActivities() {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    Space space = createSpace("spaceTestActivity", "john", "demo");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    activityManager.saveActivityNoReturn(spaceIdentity, activity);

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.ALL_STREAM);

    RealtimeListAccess<ExoSocialActivity> activitiesListAccess = activityManager.getActivitiesByFilterWithListAccess(johnIdentity, activityFilter);
    assertTrue(activitiesListAccess.getSize() > 0);

    List<ExoSocialActivity> activities = activitiesListAccess.loadAsList(0, activitiesListAccess.getSize());
    assertFalse(activities.isEmpty());

    List<String> activityIds = activitiesListAccess.loadIdsAsList(0, activitiesListAccess.getSize());
    assertFalse(activityIds.isEmpty());

    assertEquals(activity.getId(), activityIds.get(0));
    assertEquals(activity.getId(), activities.get(0).getId());
  }

  /**
   * Test {@link ActivityManager#canPinActivity(ExoSocialActivity, Identity)}
   */
  public void testCanActivity() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    Space space = createSpace("spaceTestPin", "john", "demo", "james");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    activityManager.saveActivityNoReturn(spaceIdentity, activity);
    // when
    boolean maryCanPinActivity = activityManager.canPinActivity(activity, maryIdentity);
    boolean demoCanPinActivity = activityManager.canPinActivity(activity, demoIdentity);
    boolean jamesCanPinActivity = activityManager.canPinActivity(activity, jamesIdentity);

    // then
    assertFalse(maryCanPinActivity);
    assertFalse(demoCanPinActivity);
    assertFalse(jamesCanPinActivity);

    // when
    String[] managers = new String[] { "mary" };
    String[] redactors = new String[] { "demo" };
    String[] publishers = new String[] { "james" };
    space.setRedactors(redactors);
    space.setManagers(managers);
    space.setPublishers(publishers);
    spaceService.updateSpace(space);
    assertTrue(activityManager.canPinActivity(activity, maryIdentity));
    assertFalse(activityManager.canPinActivity(activity, demoIdentity));
    assertTrue(activityManager.canPinActivity(activity, jamesIdentity));
  }

  /**
   * {@link ActivityManager#deleteComment(ExoSocialActivity, ExoSocialActivity)}
   */
  public void testDeleteComment() {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("demo activity");
    demoActivity.setUserId(demoActivity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    ExoSocialActivity maryComment = new ExoSocialActivityImpl();
    maryComment.setTitle("mary comment");
    maryComment.setUserId(maryIdentity.getId());
    activityManager.saveComment(demoActivity, maryComment);

    activityManager.deleteComment(demoActivity, maryComment);

    assertEquals("activityManager.getComments(demoActivity).size() must return: 0",
                 0,
                 activityManager.getCommentsWithListAccess(demoActivity).getSize());
  }

  /**
   * {@link ActivityManager#getActivityStreamOwnerIdentity(String)}
   */
  public void testGetActivityStreamOwnerIdentity() {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("demo activity");
    demoActivity.setUserId(demoActivity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    Identity streamOwnerIdentity = activityManager.getActivityStreamOwnerIdentity(demoActivity.getId());
    assertNotNull(streamOwnerIdentity);
    assertEquals(demoIdentity.getId(), streamOwnerIdentity.getId());

    ExoSocialActivity maryComment = new ExoSocialActivityImpl();
    maryComment.setTitle("mary comment");
    maryComment.setUserId(maryIdentity.getId());
    activityManager.saveComment(demoActivity, maryComment);

    streamOwnerIdentity = activityManager.getActivityStreamOwnerIdentity(maryComment.getId());
    assertNotNull(streamOwnerIdentity);
    assertEquals(demoIdentity.getId(), streamOwnerIdentity.getId());
  }

  /**
   * Test {@link ActivityManager#saveLike(ExoSocialActivity, Identity)}
   */
  public void testSaveLikes() {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("&\"demo activity");
    demoActivity.setUserId(demoActivity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds() must return: 0",
                 0,
                 demoActivity.getLikeIdentityIds().length);

    activityManager.saveLike(demoActivity, johnIdentity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds().length must return: 1", 1, demoActivity.getLikeIdentityIds().length);
    assertEquals("&amp;&#34;demo activity", demoActivity.getTitle());
  }

  /**
   * Test {@link ActivityManager#saveLike(ExoSocialActivity, Identity)} for case
   * not change the template param after liked.
   */
  public void testSaveLikesNotChangeTemplateParam() {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("title");
    demoActivity.setUserId(demoActivity.getId());

    Map<String, String> templateParams = new HashMap<String, String>();
    templateParams.put("link", "http://exoplatform.com?test=<script>");
    demoActivity.setTemplateParams(templateParams);

    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds() must return: 0",
                 0,
                 demoActivity.getLikeIdentityIds().length);

    activityManager.saveLike(demoActivity, johnIdentity);

    ExoSocialActivity likedActivity = activityManager.getActivity(demoActivity.getId());

    assertEquals(1, likedActivity.getLikeIdentityIds().length);
    assertEquals(templateParams.get("link"), likedActivity.getTemplateParams().get("link"));
  }

  /**
   * Test {@link ActivityManager#deleteLike(ExoSocialActivity, Identity)}
   */
  public void testDeleteLikes() {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("demo activity");
    demoActivity.setUserId(demoActivity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds() must return: 0",
                 0,
                 demoActivity.getLikeIdentityIds().length);

    activityManager.saveLike(demoActivity, johnIdentity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds().length must return: 1", 1, demoActivity.getLikeIdentityIds().length);

    activityManager.deleteLike(demoActivity, johnIdentity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds().length must return: 0", 0, demoActivity.getLikeIdentityIds().length);

    activityManager.deleteLike(demoActivity, maryIdentity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds().length must return: 0", 0, demoActivity.getLikeIdentityIds().length);

    activityManager.deleteLike(demoActivity, rootIdentity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds().length must return: 0", 0, demoActivity.getLikeIdentityIds().length);
  }

  /**
   * Test {@link ActivityManager#deleteLike(ExoSocialActivity, Identity)} for
   * case not change the template param after liked.
   */
  public void testDeleteLikesNotChangeTemplateParam() {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("title");
    demoActivity.setUserId(demoActivity.getId());

    Map<String, String> templateParams = new HashMap<String, String>();
    templateParams.put("link", "http://exoplatform.com?test=<script>");
    demoActivity.setTemplateParams(templateParams);

    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    activityManager.saveLike(demoActivity, johnIdentity);
    ExoSocialActivity likedActivity = activityManager.getActivity(demoActivity.getId());

    assertEquals(1, likedActivity.getLikeIdentityIds().length);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    activityManager.deleteLike(demoActivity, johnIdentity);
    ExoSocialActivity deleteLikeActivity = activityManager.getActivity(demoActivity.getId());

    assertEquals(0, deleteLikeActivity.getLikeIdentityIds().length);
    assertEquals(templateParams.get("link"), deleteLikeActivity.getTemplateParams().get("link"));
  }

  /**
   * Test {@link ActivityManager#getCommentsWithListAccess(ExoSocialActivity)}
   */
  public void testGetCommentWithHtmlContent() {
    String htmlString = "<span><strong>foo</strong>bar<script>zed</script></span>";
    String htmlRemovedString = "<strong>foo</strong>bar";

    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("blah blah");
    activityManager.saveActivityNoReturn(rootIdentity, activity);

    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle(htmlString);
    comment.setUserId(rootIdentity.getId());
    comment.setBody(htmlString);
    activityManager.saveComment(activity, comment);
    assertNotNull("comment.getId() must not be null", comment.getId());

    List<ExoSocialActivity> comments = activityManager.getCommentsWithListAccess(activity).loadAsList(0, 1);
    assertEquals(1, comments.size());
    assertEquals(htmlRemovedString.trim(), comments.get(0).getBody().trim());
    assertEquals(htmlRemovedString.trim(), comments.get(0).getTitle().trim());
  }

  public void testGetCommentList() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    ;
    activity.setTitle("blah blah");
    activityManager.saveActivityNoReturn(rootIdentity, activity);

    List<ExoSocialActivity> comments = new ArrayList<ExoSocialActivity>();
    for (int i = 0; i < 10; i++) {
      ExoSocialActivity comment = new ExoSocialActivityImpl();
      ;
      comment.setTitle("comment blah blah");
      comment.setUserId(rootIdentity.getId());
      waitForNextMillisecond();
      activityManager.saveComment(activity, comment);
      assertNotNull("comment.getId() must not be null", comment.getId());

      comments.add(comment);
    }

    ExoSocialActivity assertActivity = activityManager.getActivity(activity.getId());
    String[] commentIds = assertActivity.getReplyToId();
    for (int i = 1; i < commentIds.length; i++) {
      assertEquals(comments.get(i - 1).getId(), commentIds[i - 1]);
    }
  }

  /**
   * Unit Test for:
   * <p>
   * {@link ActivityManager#deleteComment(String, String)}
   */
  public void testDeleteCommentWithId() {
    final String title = "Activity Title";
    {
      ExoSocialActivity activity1 = new ExoSocialActivityImpl();
      activity1.setUserId(demoIdentity.getId());
      activity1.setTitle(title);
      activityManager.saveActivityNoReturn(demoIdentity, activity1);

      final int numberOfComments = 10;
      final String commentTitle = "Activity Comment";
      for (int i = 0; i < numberOfComments; i++) {
        ExoSocialActivity comment = new ExoSocialActivityImpl();
        ;
        comment.setUserId(demoIdentity.getId());
        comment.setTitle(commentTitle + i);
        activityManager.saveComment(activity1, comment);
      }

      RealtimeListAccess<ExoSocialActivity> commentsWithListAccess = activityManager.getCommentsWithListAccess(activity1);
      List<ExoSocialActivity> storedCommentList = commentsWithListAccess.loadAsList(0, commentsWithListAccess.getSize());

      assertEquals("storedCommentList.size() must return: " + numberOfComments, numberOfComments, storedCommentList.size());

      // delete random 2 comments
      int index1 = new Random().nextInt(numberOfComments - 1);
      int index2 = index1;
      while (index2 == index1) {
        index2 = new Random().nextInt(numberOfComments - 1);
      }

      ExoSocialActivity tobeDeletedComment1 = storedCommentList.get(index1);
      ExoSocialActivity tobeDeletedComment2 = storedCommentList.get(index2);

      activityManager.deleteComment(activity1.getId(), tobeDeletedComment1.getId());
      activityManager.deleteComment(activity1.getId(), tobeDeletedComment2.getId());

      List<ExoSocialActivity> afterDeletedCommentList = commentsWithListAccess.loadAsList(0, commentsWithListAccess.getSize());

      assertEquals("afterDeletedCommentList.size() must return: " + (numberOfComments - 2),
                   numberOfComments - 2,
                   afterDeletedCommentList.size());


    }
  }

  public void testDisableActivityType() {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);

    // Disabled activity Type
    activity.setType("cs-calendar:spaces");

    activityManager.saveActivityNoReturn(johnIdentity, activity);
    assertNull(activity.getId());

    // Disabled Custom activity Type
    activity.setType("MY_ACTIVITY");

    activityManager.saveActivityNoReturn(johnIdentity, activity);
    assertNull(activity.getId());

    // enabled activity Types
    activity.setType("DEFAULT_ACTIVITY");
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    assertNotNull(activity.getId());
    activity = activityManager.getActivity(activity.getId());
    assertNotNull(activity);
  }

  public void testCommentOnDisabledActivity() {
    String activityTitle = "disabled activity";
    String commentTitle = "Comment title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);

    // Disabled activity Type
    activity.setType("cs-calendar:spaces");
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    assertNull(activity.getId());

    // demo comments on john's activity
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle(commentTitle);
    comment.setUserId(demoIdentity.getId());
    // add comment on disabled activity
    activityManager.saveComment(activity, comment);
    // OK
    assertNull(comment.getId());
  }

  public void testCommentWithDisabledCommentActivityType() {
    String activityTitle = "disabled activity";
    String commentTitle = "Comment title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activity.setType("EnableType");
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    assertNotNull(activity.getId());

    // demo comments on john's activity
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle(commentTitle);
    // Disabled activity Type
    comment.setType("cs-calendar:spaces");
    comment.setUserId(demoIdentity.getId());
    // add comment on disabled activity
    activityManager.saveComment(activity, comment);
    // OK
    assertNull(comment.getId());
  }

  public void testActivityEditable() {
    ActivityStorage storage = Mockito.mock(ActivityStorage.class);
    IdentityManager identityManager = Mockito.mock(IdentityManager.class);
    UserACL acl = Mockito.mock(UserACL.class);
    Mockito.when(acl.getAdminGroups()).thenReturn("/platform/administrators");

    // prepare activity
    ExoSocialActivity activity = Mockito.mock(ExoSocialActivity.class);
    Mockito.when(activity.isComment()).thenReturn(false);
    Mockito.when(activity.getPosterId()).thenReturn("1");
    // prepare comment
    ExoSocialActivity comment = Mockito.mock(ExoSocialActivity.class);
    Mockito.when(comment.isComment()).thenReturn(true);
    Mockito.when(comment.getPosterId()).thenReturn("1");
    // prepare viewer
    org.exoplatform.services.security.Identity owner = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(owner.getUserId()).thenReturn("demo");
    Mockito.when(identityManager.getOrCreateUserIdentity("demo"))
           .thenReturn(new Identity("1"));
    org.exoplatform.services.security.Identity admin = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(admin.getUserId()).thenReturn("john");
    Mockito.when(identityManager.getOrCreateUserIdentity("john"))
           .thenReturn(new Identity("2"));
    Mockito.when(admin.getGroups()).thenReturn(new HashSet<>(Arrays.asList("/platform/administrators")));
    org.exoplatform.services.security.Identity mary = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(mary.getUserId()).thenReturn("mary");
    Mockito.when(identityManager.getOrCreateUserIdentity("mary"))
           .thenReturn(new Identity("3"));

    // no configuration
    // by default: edit activity/comment are all enabled
    ActivityManager manager = new ActivityManagerImpl(storage, identityManager, spaceService, relationshipManager, acl, null);
    // owner
    assertTrue(manager.isActivityEditable(activity, owner));
    assertTrue(manager.isActivityEditable(comment, owner));
    // do not allow edit automatic comment
    Mockito.when(comment.getType()).thenReturn("TestActivityType");

    InitParams params = new InitParams();
    ValuesParam param = new ValuesParam();
    param.setName(ActivitySystemTypePlugin.SYSTEM_TYPES_PARAM);
    param.setValues(Collections.singletonList("TestActivityType"));
    params.addParameter(param);
    ActivitySystemTypePlugin plugin = new ActivitySystemTypePlugin(params);
    manager.addSystemActivityDefinition(plugin);

    assertFalse(manager.isActivityEditable(comment, owner));

    // manager is not able to edit other activity
    assertFalse(manager.isActivityEditable(activity, admin));
    // not manager
    assertFalse(manager.isActivityEditable(activity, mary));

    // InitParams configuration
    params = Mockito.mock(InitParams.class);
    Mockito.when(params.containsKey(ActivityManagerImpl.ENABLE_MANAGER_EDIT_COMMENT)).thenReturn(true);
    Mockito.when(params.containsKey(ActivityManagerImpl.ENABLE_EDIT_COMMENT)).thenReturn(true);
    ValueParam falseVal = new ValueParam();
    falseVal.setValue("false");
    // not enable edit comment
    Mockito.when(params.getValueParam(ActivityManagerImpl.ENABLE_MANAGER_EDIT_COMMENT)).thenReturn(falseVal);
    Mockito.when(params.getValueParam(ActivityManagerImpl.ENABLE_EDIT_COMMENT)).thenReturn(falseVal);
    manager = new ActivityManagerImpl(storage, identityManager, spaceService, relationshipManager, acl, params);
    //
    assertFalse(manager.isActivityEditable(comment, admin));
    assertFalse(manager.isActivityEditable(comment, owner));
    assertTrue(manager.isActivityEditable(activity, owner));
    assertFalse(manager.isActivityEditable(activity, admin));

    // not enable edit activity
    Mockito.when(params.containsKey(ActivityManagerImpl.ENABLE_MANAGER_EDIT_ACTIVITY)).thenReturn(true);
    Mockito.when(params.containsKey(ActivityManagerImpl.ENABLE_EDIT_ACTIVITY)).thenReturn(true);
    Mockito.when(params.getValueParam(ActivityManagerImpl.ENABLE_MANAGER_EDIT_ACTIVITY)).thenReturn(falseVal);
    Mockito.when(params.getValueParam(ActivityManagerImpl.ENABLE_EDIT_ACTIVITY)).thenReturn(falseVal);
    manager = new ActivityManagerImpl(storage, identityManager, spaceService, relationshipManager, acl, params);
    //
    assertFalse(manager.isActivityEditable(activity, owner));
    assertFalse(manager.isActivityEditable(activity, admin));
  }

  public void testActivityViewable() {
    ActivityStorage storage = Mockito.mock(ActivityStorage.class);
    IdentityManager identityManager = Mockito.mock(IdentityManager.class);
    RelationshipManager relationshipManager = Mockito.mock(RelationshipManager.class);
    UserACL acl = Mockito.mock(UserACL.class);
    Mockito.when(acl.getAdminGroups()).thenReturn("/platform/administrators");

    // prepare activity
    ExoSocialActivity activity = Mockito.mock(ExoSocialActivity.class);
    Mockito.when(activity.isComment()).thenReturn(false);
    Mockito.when(activity.getPosterId()).thenReturn("1");
    // prepare comment
    ExoSocialActivity comment = Mockito.mock(ExoSocialActivity.class);
    Mockito.when(comment.isComment()).thenReturn(true);
    Mockito.when(comment.getPosterId()).thenReturn("1");
    Mockito.when(identityManager.getIdentity("1")).thenReturn(rootIdentity);

    // prepare viewer
    org.exoplatform.services.security.Identity owner = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(owner.getUserId()).thenReturn("demo");
    Mockito.when(identityManager.getOrCreateUserIdentity("demo"))
           .thenReturn(new Identity("1"));
    org.exoplatform.services.security.Identity admin = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(admin.getUserId()).thenReturn("john");
    Mockito.when(identityManager.getOrCreateUserIdentity("john")).thenReturn(johnIdentity);
    Mockito.when(admin.getGroups()).thenReturn(Collections.singleton("/platform/administrators"));
    Mockito.when(admin.getMemberships()).thenReturn(Collections.singleton(new MembershipEntry("/platform/administrators")));
    Mockito.when(admin.isMemberOf(acl.getAdminGroups())).thenReturn(true);
    org.exoplatform.services.security.Identity mary = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(mary.getUserId()).thenReturn("mary");
    Mockito.when(identityManager.getOrCreateUserIdentity("mary")).thenReturn(maryIdentity);

    // no configuration
    // by default: edit activity/comment are all enabled
    ActivityManager manager = new ActivityManagerImpl(storage, identityManager, spaceService, relationshipManager, acl, null);
    // owner
    assertTrue(manager.isActivityViewable(activity, owner));
    assertTrue(manager.isActivityViewable(comment, owner));
    Mockito.when(comment.getType()).thenReturn("TestActivityType");
    assertTrue(manager.isActivityViewable(comment, owner));
    assertTrue(manager.isActivityViewable(activity, admin));
    assertFalse(manager.isActivityViewable(activity, mary));

    Mockito.when(relationshipManager.getStatus(rootIdentity, maryIdentity)).thenReturn(Type.CONFIRMED);

    assertTrue(manager.isActivityViewable(activity, mary));
  }

  public void testActivityTypePlugin() {
    ActivityStorage storage = Mockito.mock(ActivityStorage.class);
    IdentityManager identityManager = Mockito.mock(IdentityManager.class);
    UserACL acl = Mockito.mock(UserACL.class);
    Mockito.when(acl.getAdminGroups()).thenReturn("/platform/administrators");

    String specificActivityType = "SpecificActivityType";

    // prepare activity
    ExoSocialActivity activity = Mockito.mock(ExoSocialActivity.class);
    Mockito.when(activity.isComment()).thenReturn(false);
    Mockito.when(activity.getType()).thenReturn(specificActivityType);
    Mockito.when(activity.getPosterId()).thenReturn("1");
    Mockito.when(activity.getTitle()).thenReturn("Activity title");
    // prepare viewer
    org.exoplatform.services.security.Identity owner = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(owner.getUserId()).thenReturn("demo");
    Mockito.when(identityManager.getOrCreateUserIdentity("demo"))
           .thenReturn(new Identity("1"));

    // no configuration
    // by default: edit activity/comment are all enabled
    ActivityManager manager = new ActivityManagerImpl(storage, identityManager, spaceService, relationshipManager, acl, null);
    // owner
    assertTrue(manager.isActivityEditable(activity, owner));
    assertTrue(manager.isActivityViewable(activity, owner));
    assertTrue(manager.isActivityDeletable(activity, owner));
    assertEquals("Activity title", manager.getActivityTitle(activity));

    AtomicBoolean viewwable = new AtomicBoolean(false);
    AtomicBoolean editable = new AtomicBoolean(false);
    AtomicBoolean deletable = new AtomicBoolean(false);
    manager.addActivityTypePlugin(new ActivityTypePlugin(null) {
      @Override
      public String getActivityType() {
        return specificActivityType;
      }

      @Override
      public boolean isActivityEditable(ExoSocialActivity activity, org.exoplatform.services.security.Identity userAclIdentity) {
        return editable.get();
      }

      @Override
      public boolean isActivityDeletable(ExoSocialActivity activity, org.exoplatform.services.security.Identity userAclIdentity) {
        return deletable.get();
      }

      @Override
      public boolean isActivityViewable(ExoSocialActivity activity, org.exoplatform.services.security.Identity userAclIdentity) {
        return viewwable.get();
      }

      @Override
      public String getActivityTitle(ExoSocialActivity activity) {
        return "Activity Plugin title";
      }
    });

    assertFalse(manager.isActivityEditable(activity, owner));
    editable.set(true);
    assertTrue(manager.isActivityEditable(activity, owner));

    assertFalse(manager.isActivityViewable(activity, owner));
    viewwable.set(true);
    assertTrue(manager.isActivityViewable(activity, owner));

    assertFalse(manager.isActivityDeletable(activity, owner));
    deletable.set(true);
    assertTrue(manager.isActivityDeletable(activity, owner));
    assertEquals("Activity Plugin title", manager.getActivityTitle(activity));
  }

  public void testActivityNotificationEnabling() {
    ActivityStorage storage = Mockito.mock(ActivityStorage.class);
    IdentityManager identityManager = Mockito.mock(IdentityManager.class);
    RelationshipManager relationshipManager = Mockito.mock(RelationshipManager.class);
    ActivityManager activityManager = new ActivityManagerImpl(storage,
                                                              identityManager,
                                                              spaceService,
                                                              relationshipManager,
                                                              null,
                                                              null);
    String activityType = "TestActivityType";
    String activityType2 = "TestActivityType2";
    String activityType3 = "TestActivityType3";

    addActivityTypePlugin(activityManager, activityType, false);
    addActivityTypePlugin(activityManager, activityType2, true);

    assertFalse(activityManager.isNotificationEnabled(null));
    assertFalse(activityManager.isNotificationEnabled(null, null));

    ExoSocialActivity activity = mock(ExoSocialActivity.class);
    assertTrue(activityManager.isNotificationEnabled(activity));
    assertTrue(activityManager.isNotificationEnabled(activity, null));
    when(activity.getType()).thenReturn(activityType);
    assertFalse(activityManager.isNotificationEnabled(activity, null));
    when(activity.getType()).thenReturn(activityType2);
    assertTrue(activityManager.isNotificationEnabled(activity, null));
    assertFalse(activityManager.isNotificationEnabled(activity, "root3"));
    assertTrue(activityManager.isNotificationEnabled(activity, "root2"));
    when(activity.getType()).thenReturn(activityType3);
    assertTrue(activityManager.isNotificationEnabled(activity, null));
    when(activity.isHidden()).thenReturn(true);
    assertFalse(activityManager.isNotificationEnabled(activity, null));
  }

  public void testActivityDeletable() {
    ActivityStorage storage = Mockito.mock(ActivityStorage.class);
    IdentityManager identityManager = Mockito.mock(IdentityManager.class);
    SpaceService spaceService = Mockito.mock(SpaceService.class);
    UserACL acl = Mockito.mock(UserACL.class);

    // no configuration
    // by default: edit activity/comment are all enabled
    ActivityManagerImpl activityManager = new ActivityManagerImpl(storage,
                                                                  identityManager,
                                                                  spaceService,
                                                                  relationshipManager,
                                                                  acl,
                                                                  null);
    Mockito.when(acl.getAdminGroups()).thenReturn("/platform/administrators");

    Mockito.when(spaceService.isSuperManager(Mockito.eq("john"))).thenReturn(true);
    Mockito.when(spaceService.isSuperManager(Mockito.eq("mary"))).thenReturn(false);
    Mockito.when(spaceService.isSuperManager(Mockito.eq("james"))).thenReturn(false);

    // prepare activity
    ExoSocialActivity activity = Mockito.mock(ExoSocialActivity.class);
    Mockito.when(activity.isComment()).thenReturn(false);
    Mockito.when(activity.getPosterId()).thenReturn("1");
    ActivityStreamImpl activityStream = new ActivityStreamImpl();
    activityStream.setType(ActivityStream.Type.USER);
    activityStream.setPrettyId("demo");
    Mockito.when(activity.getActivityStream()).thenReturn(activityStream);

    // prepare comment
    ExoSocialActivity comment = Mockito.mock(ExoSocialActivity.class);
    Mockito.when(comment.isComment()).thenReturn(true);
    Mockito.when(comment.getPosterId()).thenReturn("1");

    // prepare viewer
    org.exoplatform.services.security.Identity owner = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(owner.getUserId()).thenReturn("demo");
    Mockito.when(identityManager.getOrCreateUserIdentity("demo"))
           .thenReturn(new Identity("1"));
    org.exoplatform.services.security.Identity admin = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(admin.getUserId()).thenReturn("john");
    Mockito.when(identityManager.getOrCreateUserIdentity("john"))
           .thenReturn(new Identity("2"));
    Mockito.when(admin.getGroups()).thenReturn(new HashSet<>(Arrays.asList("/platform/administrators")));
    org.exoplatform.services.security.Identity mary = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(mary.getUserId()).thenReturn("mary");
    Mockito.when(identityManager.getOrCreateUserIdentity("mary"))
           .thenReturn(new Identity("3"));
    org.exoplatform.services.security.Identity james = Mockito.mock(org.exoplatform.services.security.Identity.class);
    Mockito.when(james.getUserId()).thenReturn("james");
    Mockito.when(identityManager.getOrCreateUserIdentity("james"))
           .thenReturn(new Identity("4"));

    // owner
    assertTrue(activityManager.isActivityDeletable(activity, owner));
    assertTrue(activityManager.isActivityDeletable(comment, owner));

    // manager is able to delete other user's activity
    assertTrue(activityManager.isActivityDeletable(activity, admin));

    // member is not able to delete other user's activity
    assertFalse(activityManager.isActivityDeletable(activity, mary));
    assertFalse(activityManager.isActivityDeletable(comment, mary));

    // Test on space activity
    activityStream.setType(ActivityStream.Type.SPACE);
    activityStream.setPrettyId("demo_space");

    Space space = new Space();
    Mockito.when(spaceService.getSpaceByPrettyName("demo_space")).thenReturn(space);

    Mockito.when(spaceService.canManageSpace(space, "john")).thenReturn(true);
    Mockito.when(spaceService.canManageSpace(space, "mary")).thenReturn(true);
    Mockito.when(spaceService.canManageSpace(space, "james")).thenReturn(false);

    assertTrue(activityManager.isActivityDeletable(activity, owner));
    assertTrue(activityManager.isActivityDeletable(activity, mary));
    assertTrue(activityManager.isActivityDeletable(activity, admin));
    assertFalse(activityManager.isActivityDeletable(activity, james));

    Map<String, String> templateParams = new HashMap<>();
    when(activity.getTemplateParams()).thenReturn(templateParams);
    templateParams.put(ActivityManagerImpl.REMOVABLE, "false");
    assertFalse(activityManager.isActivityDeletable(activity, owner));
    assertTrue(activityManager.isActivityDeletable(activity, admin));
    assertTrue(activityManager.isActivityDeletable(activity, mary));
    assertFalse(activityManager.isActivityDeletable(activity, james));

    templateParams.put(ActivityManagerImpl.REMOVABLE, "true");
    assertTrue(activityManager.isActivityDeletable(activity, owner));
    assertTrue(activityManager.isActivityDeletable(activity, admin));
    assertTrue(activityManager.isActivityDeletable(activity, mary));
    assertFalse(activityManager.isActivityDeletable(activity, james));
  }

  public void testSaveActivitiesNoReturn() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    // test for reserving order of map values for i18n activity
    Map<String, String> templateParams = new LinkedHashMap<String, String>();
    templateParams.put("key1", "value 1");
    templateParams.put("key2", "value 2");
    templateParams.put("key3", "value 3");
    activity.setTemplateParams(templateParams);
    activity.setTitle(activityTitle);
    activity.setUserId(userId);

    //
    activity.isHidden(false);
    activity.isLocked(true);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());
    Map<String, String> gotTemplateParams = activity.getTemplateParams();
    assertEquals("value 1", gotTemplateParams.get("key1"));
    assertEquals("value 2", gotTemplateParams.get("key2"));
    assertEquals("value 3", gotTemplateParams.get("key3"));

    //
    assertTrue(activity.isLocked());
    assertFalse(activity.isHidden());
  }

  /**
   * Test {@link ActivityManager#saveActivity(ExoSocialActivity)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3
   */
  public void testSaveActivityNoReturnNotStreamOwner() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());
  }

  /**
   * Tests {@link ActivityManager#getParentActivity(ExoSocialActivity)}.
   */
  public void testGetParentActivity() {
    populateActivityMass(demoIdentity, 1);
    ExoSocialActivity demoActivity = activityManager.getActivitiesWithListAccess(demoIdentity).load(0, 1)[0];
    assertNotNull("demoActivity must be false", demoActivity);
    assertNull(activityManager.getParentActivity(demoActivity));

    // comment
    ExoSocialActivityImpl comment = new ExoSocialActivityImpl();
    comment.setTitle("comment");
    comment.setUserId(demoIdentity.getId());
    activityManager.saveComment(demoActivity, comment);
    ExoSocialActivity gotComment = activityManager.getCommentsWithListAccess(demoActivity).load(0, 1)[0];
    assertNotNull("gotComment must not be null", gotComment);
    //
    ExoSocialActivity parentActivity = activityManager.getParentActivity(gotComment);
    assertNotNull(parentActivity);
    assertEquals("parentActivity.getId() must return: " + demoActivity.getId(),
                 demoActivity.getId(),
                 parentActivity.getId());
    assertEquals("parentActivity.getTitle() must return: " + demoActivity.getTitle(),
                 demoActivity.getTitle(),
                 parentActivity.getTitle());
    assertEquals("parentActivity.getUserId() must return: " + demoActivity.getUserId(),
                 demoActivity.getUserId(),
                 parentActivity.getUserId());
  }

  @SneakyThrows
  public void testGetActivitiesByUser() {
    String activityTitle = "title";
    String userId = rootIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(rootIdentity, activity);
    //
    activity = activityManager.getActivity(String.valueOf(activity.getId()));

    assertNotNull(activity);
    assertEquals(activityTitle, activity.getTitle());
    assertEquals(userId, activity.getUserId());

    RealtimeListAccess<ExoSocialActivity> activities = activityManager.getActivitiesWithListAccess(rootIdentity);

    ExoSocialActivity[] activitie = activities.load(0, 10);
    assertEquals(1, activitie.length);
    //
    for (int i = 0; i < 20; i++) {
      activity = new ExoSocialActivityImpl();
      activity.setTitle(activityTitle + " " + i);
      activity.setUserId(userId);
      activity.setCategoryIds(Arrays.asList(i + 1l, i + 2l));
      //
      activityManager.saveActivityNoReturn(rootIdentity, activity);
    }
    activities = activityManager.getActivitiesWithListAccess(rootIdentity);
    //
    assertEquals(20, activities.load(0, 20).length);
    //
    List<ExoSocialActivity> activityList = Arrays.asList(activities.load(0, activities.getSize()));
    assertEquals(21, activityList.size());
  }

  @SneakyThrows
  public void testGetActivitiesByUserAndConnectionsAndSpaces() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to 'john' user stream by 'john'");
    activity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to 'mary' user stream by 'demo'");
    activity.setUserId(demoIdentity.getId());
    activityManager.saveActivityNoReturn(maryIdentity, activity);

    Space space = this.getSpaceInstance(0);
    restartTransaction();

    deleteSpaceAutomaticActivities(space);

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.ALL_STREAM);

    RealtimeListAccess<ExoSocialActivity> activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals("Demo activity posted to mary stream must be the only activity to return", 1, activities.getSize());
    assertEquals(1, activities.loadAsList(0, 100).size());
    assertEquals(1, activities.loadIdsAsList(0, 100).size());

    relationshipManager.inviteToConnect(demoIdentity, johnIdentity);
    relationshipManager.confirm(demoIdentity, johnIdentity);
    restartTransaction();

    deleteRelationshipAutomaticActivities(demoIdentity);
    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals("Demo activity posted to mary stream and john's stream activity must be the only activities to return", 2, activities.getSize());
    assertEquals(2, activities.loadAsList(0, 100).size());
    assertEquals(2, activities.loadIdsAsList(0, 100).size());

    // demo posts activities to space
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    for (int i = 0; i < 10; i++) {
      activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title: " + i);
      activity.setUserId(johnIdentity.getId());
      activityManager.saveActivityNoReturn(spaceIdentity, activity);
    }
    restartTransaction();

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(12, activities.getSize());
    assertEquals(12, activities.loadAsList(0, 100).size());
    assertEquals(12, activities.loadIdsAsList(0, 100).size());

    spaceService.removeMember(space, demoIdentity.getRemoteId());
    ((CachedActivityStorage) activityStorage).clearCache();
    restartTransaction();

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(2, activities.getSize());
    assertEquals(2, activities.loadAsList(0, 100).size());
    assertEquals(2, activities.loadIdsAsList(0, 100).size());

    activities = activityManager.getActivitiesByFilterWithListAccess(johnIdentity, activityFilter);
    assertEquals(11, activities.getSize());
    assertEquals(11, activities.loadAsList(0, 100).size());
    assertEquals(11, activities.loadIdsAsList(0, 100).size());

    relationshipManager.deny(demoIdentity, johnIdentity);

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(1, activities.getSize());
    assertEquals(1, activities.loadAsList(0, 100).size());
    assertEquals(1, activities.loadIdsAsList(0, 100).size());

    activities = activityManager.getActivitiesByFilterWithListAccess(johnIdentity, activityFilter);
    assertEquals(11, activities.getSize());
    assertEquals(11, activities.loadAsList(0, 100).size());
    assertEquals(11, activities.loadIdsAsList(0, 100).size());
  }

  @SneakyThrows
  public void testGetActivitiesPostedByUser() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to 'john' user stream by 'john'");
    activity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to 'mary' user stream by 'demo'");
    activity.setUserId(demoIdentity.getId());
    activityManager.saveActivityNoReturn(maryIdentity, activity);

    activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to own stream");
    activity.setUserId(demoIdentity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, activity);

    Space space = this.getSpaceInstance(0);
    restartTransaction();

    deleteSpaceAutomaticActivities(space);

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.USER_STREAM);

    RealtimeListAccess<ExoSocialActivity> activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(2, activities.getSize());
    assertEquals(2, activities.loadAsList(0, 100).size());
    assertEquals(2, activities.loadIdsAsList(0, 100).size());

    relationshipManager.inviteToConnect(demoIdentity, johnIdentity);
    relationshipManager.confirm(demoIdentity, johnIdentity);
    restartTransaction();

    deleteRelationshipAutomaticActivities(demoIdentity);
    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(2, activities.getSize());
    assertEquals(2, activities.loadAsList(0, 100).size());
    assertEquals(2, activities.loadIdsAsList(0, 100).size());

    // demo posts activities to space
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    for (int i = 0; i < 10; i++) {
      activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title: " + i);
      activity.setUserId(demoIdentity.getId());
      activityManager.saveActivityNoReturn(spaceIdentity, activity);

      activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title: " + i);
      activity.setUserId(johnIdentity.getId());
      activityManager.saveActivityNoReturn(spaceIdentity, activity);
    }
    restartTransaction();

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(12, activities.getSize());
    assertEquals(12, activities.loadAsList(0, 100).size());
    assertEquals(12, activities.loadIdsAsList(0, 100).size());

    spaceService.removeMember(space, demoIdentity.getRemoteId());
    ((CachedActivityStorage) activityStorage).clearCache();
    restartTransaction();

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(2, activities.getSize());
    assertEquals(2, activities.loadAsList(0, 100).size());
    assertEquals(2, activities.loadIdsAsList(0, 100).size());
  }

  @SneakyThrows
  public void testGetActivitiesBySpace() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to 'john' user stream by 'john'");
    activity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to 'mary' user stream by 'demo'");
    activity.setUserId(demoIdentity.getId());
    activityManager.saveActivityNoReturn(maryIdentity, activity);

    activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to own stream");
    activity.setUserId(demoIdentity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, activity);

    Space space1 = this.getSpaceInstance(0);
    Space space2 = this.getSpaceInstance(1);
    restartTransaction();

    Identity space1Identity = identityManager.getOrCreateSpaceIdentity(space1.getPrettyName());
    Identity space2Identity = identityManager.getOrCreateSpaceIdentity(space2.getPrettyName());

    deleteSpaceAutomaticActivities(space1);
    deleteSpaceAutomaticActivities(space2);

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.ANY_SPACE_ACTIVITY);
    activityFilter.setSpaceIdentityId(space1Identity.getIdentityId());

    relationshipManager.inviteToConnect(demoIdentity, johnIdentity);
    relationshipManager.confirm(demoIdentity, johnIdentity);
    restartTransaction();

    deleteRelationshipAutomaticActivities(demoIdentity);
    RealtimeListAccess<ExoSocialActivity> activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(0, activities.getSize());
    assertEquals(0, activities.loadAsList(0, 100).size());
    assertEquals(0, activities.loadIdsAsList(0, 100).size());

    for (int i = 0; i < 10; i++) {
      activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title Space 1: " + i);
      activity.setUserId(demoIdentity.getId());
      activityManager.saveActivityNoReturn(space1Identity, activity);

      activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title Space 2: " + i);
      activity.setUserId(demoIdentity.getId());
      activityManager.saveActivityNoReturn(space2Identity, activity);
    }
    restartTransaction();

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(10, activities.getSize());
    assertEquals(10, activities.loadAsList(0, 100).size());
    assertEquals(10, activities.loadIdsAsList(0, 100).size());

    spaceService.removeMember(space1, demoIdentity.getRemoteId());
    ((CachedActivityStorage) activityStorage).clearCache();
    restartTransaction();

    assertThrows(IllegalAccessException.class,
                 () -> activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter));
  }

  @SneakyThrows
  public void testGetActivitiesBySpaceAndUser() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to 'john' user stream by 'john'");
    activity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to 'mary' user stream by 'demo'");
    activity.setUserId(demoIdentity.getId());
    activityManager.saveActivityNoReturn(maryIdentity, activity);

    activity = new ExoSocialActivityImpl();
    activity.setTitle("Post activity to own stream");
    activity.setUserId(demoIdentity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, activity);

    Space space1 = this.getSpaceInstance(0);
    Space space2 = this.getSpaceInstance(1);
    restartTransaction();

    Identity space1Identity = identityManager.getOrCreateSpaceIdentity(space1.getPrettyName());
    Identity space2Identity = identityManager.getOrCreateSpaceIdentity(space2.getPrettyName());

    deleteSpaceAutomaticActivities(space1);
    deleteSpaceAutomaticActivities(space2);

    ActivityFilter spaceActivityFilter = new ActivityFilter();
    spaceActivityFilter.setStreamType(ActivityStreamType.ANY_SPACE_ACTIVITY);
    spaceActivityFilter.setSpaceIdentityId(space1Identity.getIdentityId());
    spaceActivityFilter.setUserId(demoIdentity.getIdentityId());

    ActivityFilter userActivityFilter = new ActivityFilter();
    userActivityFilter.setStreamType(ActivityStreamType.USER_STREAM);
    userActivityFilter.setSpaceIdentityId(space1Identity.getIdentityId());
    userActivityFilter.setUserId(demoIdentity.getIdentityId());

    relationshipManager.inviteToConnect(demoIdentity, johnIdentity);
    relationshipManager.confirm(demoIdentity, johnIdentity);
    restartTransaction();

    deleteRelationshipAutomaticActivities(demoIdentity);
    RealtimeListAccess<ExoSocialActivity> activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, spaceActivityFilter);
    assertEquals(0, activities.getSize());
    assertEquals(0, activities.loadAsList(0, 100).size());
    assertEquals(0, activities.loadIdsAsList(0, 100).size());

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, userActivityFilter);
    assertEquals(0, activities.getSize());
    assertEquals(0, activities.loadAsList(0, 100).size());
    assertEquals(0, activities.loadIdsAsList(0, 100).size());

    for (int i = 0; i < 10; i++) {
      activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title Space 1: " + i);
      activity.setUserId(johnIdentity.getId());
      activityManager.saveActivityNoReturn(space1Identity, activity);

      activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title Space 2: " + i);
      activity.setUserId(demoIdentity.getId());
      activityManager.saveActivityNoReturn(space2Identity, activity);
    }
    restartTransaction();

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, spaceActivityFilter);
    assertEquals(0, activities.getSize());
    assertEquals(0, activities.loadAsList(0, 100).size());
    assertEquals(0, activities.loadIdsAsList(0, 100).size());
    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, userActivityFilter);
    assertEquals(0, activities.getSize());
    assertEquals(0, activities.loadAsList(0, 100).size());
    assertEquals(0, activities.loadIdsAsList(0, 100).size());

    for (int i = 0; i < 10; i++) {
      activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title Space 1: " + i);
      activity.setUserId(demoIdentity.getId());
      activityManager.saveActivityNoReturn(space1Identity, activity);
    }
    restartTransaction();

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, spaceActivityFilter);
    assertEquals(10, activities.getSize());
    assertEquals(10, activities.loadAsList(0, 100).size());
    assertEquals(10, activities.loadIdsAsList(0, 100).size());
    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, userActivityFilter);
    assertEquals(10, activities.getSize());
    assertEquals(10, activities.loadAsList(0, 100).size());
    assertEquals(10, activities.loadIdsAsList(0, 100).size());

    spaceService.removeMember(space1, demoIdentity.getRemoteId());
    ((CachedActivityStorage) activityStorage).clearCache();
    restartTransaction();

    assertThrows(IllegalAccessException.class,
                 () -> activityManager.getActivitiesByFilterWithListAccess(demoIdentity, spaceActivityFilter));
    spaceActivityFilter.setSpaceIdentityId(55896473l);
    assertThrows(ObjectNotFoundException.class,
                 () -> activityManager.getActivitiesByFilterWithListAccess(demoIdentity, spaceActivityFilter));
    assertThrows(IllegalAccessException.class,
                 () -> activityManager.getActivitiesByFilterWithListAccess(demoIdentity, userActivityFilter));
    userActivityFilter.setSpaceIdentityId(55896473l);
    assertThrows(ObjectNotFoundException.class,
                 () -> activityManager.getActivitiesByFilterWithListAccess(demoIdentity, userActivityFilter));
  }

  @SneakyThrows
  public void testGetActivitiesWhenManager() {
    Space space = this.getSpaceInstance(0);
    restartTransaction();
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());

    deleteSpaceAutomaticActivities(space);

    spaceService.removeMember(space, johnIdentity.getRemoteId());
    ((CachedActivityStorage) activityStorage).clearCache();
    restartTransaction();

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setSpaceIdentityId(spaceIdentity.getIdentityId());
    activityFilter.setStreamType(ActivityStreamType.ANY_SPACE_ACTIVITY);

    RealtimeListAccess<ExoSocialActivity> activities = activityManager.getActivitiesByFilterWithListAccess(johnIdentity,
                                                                                                           activityFilter);
    assertEquals(0, activities.getSize());
    assertEquals(0, activities.loadAsList(0, 100).size());
    assertEquals(0, activities.loadIdsAsList(0, 100).size());

    // demo posts activities to space
    for (int i = 0; i < 10; i++) {
      ExoSocialActivity activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title: " + i);
      activity.setUserId(demoIdentity.getId());
      activityManager.saveActivityNoReturn(spaceIdentity, activity);

      activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title: " + i);
      activity.setUserId(johnIdentity.getId());
      activityManager.saveActivityNoReturn(spaceIdentity, activity);
    }
    restartTransaction();

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(20, activities.getSize());
    assertEquals(20, activities.loadAsList(0, 100).size());
    assertEquals(20, activities.loadIdsAsList(0, 100).size());

    activities = activityManager.getActivitiesByFilterWithListAccess(johnIdentity, activityFilter);
    assertEquals(20, activities.getSize());
    assertEquals(20, activities.loadAsList(0, 100).size());
    assertEquals(20, activities.loadIdsAsList(0, 100).size());

    activityFilter.setSpaceIdentityId(0l);
    activityFilter.setStreamType(ActivityStreamType.ALL_STREAM);
    activities = activityManager.getActivitiesByFilterWithListAccess(johnIdentity, activityFilter);
    assertEquals(0, activities.getSize());
    assertEquals(0, activities.loadAsList(0, 100).size());
    assertEquals(0, activities.loadIdsAsList(0, 100).size());

    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(20, activities.getSize());
    assertEquals(20, activities.loadAsList(0, 100).size());
    assertEquals(20, activities.loadIdsAsList(0, 100).size());

    activityFilter.setUserId(johnIdentity.getIdentityId());
    activityFilter.setStreamType(ActivityStreamType.USER_STREAM);
    activities = activityManager.getActivitiesByFilterWithListAccess(johnIdentity, activityFilter);
    assertEquals(0, activities.getSize());
    assertEquals(0, activities.loadAsList(0, 100).size());
    assertEquals(0, activities.loadIdsAsList(0, 100).size());
    activities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(10, activities.getSize());
    assertEquals(10, activities.loadAsList(0, 100).size());
    assertEquals(10, activities.loadIdsAsList(0, 100).size());
  }

  @SneakyThrows
  public void testGetActivitiesWithLastCommentedFirst() {
    ExoSocialActivity johnActivity = new ExoSocialActivityImpl();
    johnActivity.setTitle("Post activity to 'john' user stream by 'john'");
    johnActivity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, johnActivity);
    // The stream is ordered by a millisecond date alone: each save whose order is asserted lands in its own millisecond
    Thread.sleep(10);

    ExoSocialActivity maryActivity = new ExoSocialActivityImpl();
    maryActivity.setTitle("Post activity to 'mary' user stream by 'demo'");
    maryActivity.setUserId(demoIdentity.getId());
    activityManager.saveActivityNoReturn(maryIdentity, maryActivity);

    Space space = this.getSpaceInstance(0);
    restartTransaction();

    relationshipManager.inviteToConnect(demoIdentity, johnIdentity);
    relationshipManager.confirm(demoIdentity, johnIdentity);
    restartTransaction();

    deleteSpaceAutomaticActivities(space);
    deleteRelationshipAutomaticActivities(demoIdentity);
    restartTransaction();

    // demo posts activities to space
    List<ExoSocialActivity> spaceActivities = new ArrayList<>();
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    for (int i = 0; i < 10; i++) {
      ExoSocialActivity activity = new ExoSocialActivityImpl();
      activity.setTitle("Activity Title: " + i);
      activity.setUserId(johnIdentity.getId());
      Thread.sleep(10);
      activityManager.saveActivityNoReturn(spaceIdentity, activity);
      spaceActivities.add(0, activity);
    }
    restartTransaction();

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.ALL_STREAM);
    RealtimeListAccess<ExoSocialActivity> activitiesListAccess = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(12, activitiesListAccess.getSize());

    List<ExoSocialActivity> activities = activitiesListAccess.loadAsList(0, 100);
    assertEquals(12, activities.size());

    List<String> activityIds = activitiesListAccess.loadIdsAsList(0, 100);
    assertEquals(12, activityIds.size());

    for (int i = 0; i < activities.size(); i++) {
      assertEquals(activityIds.get(i), activities.get(i).getId());
    }

    for (int i = 0; i < spaceActivities.size(); i++) {
      assertEquals(String.format("Activity n°%s doesn't match", i),
                   activityIds.get(i),
                   spaceActivities.get(i).getId());
    }
    assertEquals(activityIds.get(10), maryActivity.getId());
    assertEquals(activityIds.get(11), johnActivity.getId());

    ExoSocialActivity johnActivityComment = new ExoSocialActivityImpl();
    johnActivityComment.setTitle("John's activity comment");
    johnActivityComment.setUserId(rootIdentity.getId());
    Thread.sleep(10);
    activityManager.saveComment(johnActivity, johnActivityComment);

    activitiesListAccess = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(12, activitiesListAccess.getSize());

    activities = activitiesListAccess.loadAsList(0, 100);
    assertEquals(johnActivity.getId(), activities.get(0).getId());

    activityIds = activitiesListAccess.loadIdsAsList(0, 100);
    assertEquals(johnActivity.getId(), activityIds.get(0));

    ExoSocialActivity maryActivityComment = new ExoSocialActivityImpl();
    maryActivityComment.setTitle("Mary's activity comment");
    maryActivityComment.setUserId(rootIdentity.getId());
    Thread.sleep(10);
    activityManager.saveComment(maryActivity, maryActivityComment);

    activitiesListAccess = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(12, activitiesListAccess.getSize());

    activities = activitiesListAccess.loadAsList(0, 100);
    assertEquals(maryActivity.getId(), activities.get(0).getId());

    activityIds = activitiesListAccess.loadIdsAsList(0, 100);
    assertEquals(maryActivity.getId(), activityIds.get(0));
  }

  @SneakyThrows
  public void testGetActivitiesByCategoryIds() throws ActivityStorageException {
    String activityTitle = "title";
    String userId = rootIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(rootIdentity, activity);
    //
    activity = activityManager.getActivity(String.valueOf(activity.getId()));

    assertNotNull(activity);
    assertEquals(activityTitle, activity.getTitle());
    assertEquals(userId, activity.getUserId());

    RealtimeListAccess<ExoSocialActivity> activities = activityManager.getActivitiesWithListAccess(rootIdentity);

    ExoSocialActivity[] activitie = activities.load(0, 10);
    assertEquals(1, activitie.length);
    //
    for (int i = 0; i < 20; i++) {
      activity = new ExoSocialActivityImpl();
      activity.setTitle(activityTitle + " " + i);
      activity.setUserId(userId);
      activity.setCategoryIds(Arrays.asList(i + 1l, i + 2l));
      //
      activityManager.saveActivityNoReturn(rootIdentity, activity);
    }
    activities = activityManager.getActivitiesWithListAccess(rootIdentity);
    //
    assertEquals(20, activities.load(0, 20).length);
    //
    List<ExoSocialActivity> activityList = Arrays.asList(activities.load(0, activities.getSize()));
    assertEquals(21, activityList.size());

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.ALL_STREAM);
    activityFilter.setCategoryIds(Collections.singletonList(2l));
    activities = activityManager.getActivitiesByFilterWithListAccess(rootIdentity, activityFilter);
    assertEquals(2, activities.getSize());

    activityList = Arrays.asList(activities.load(0, 10));
    assertEquals(2, activityList.size());
    assertNotNull(activityList.get(0).getCategoryIds());
    assertEquals(2, activityList.get(0).getCategoryIds().size());
    assertTrue(activityList.get(0).getCategoryIds().contains(2l));

    // Exclude category
    activityFilter = new ActivityFilter();
    activityFilter.setCategoryIds(Collections.singletonList(2L));
    activityFilter.setExcludedCategoryIds(Collections.singletonList(1L));
    activities = activityManager.getActivitiesByFilterWithListAccess(rootIdentity, activityFilter);
    assertEquals(1, activities.getSize());
  }

  /**
   * Test {@link ActivityManager#updateActivity(ExoSocialActivity)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3
   */
  public void testUpdateActivity() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());

    String newTitle = "new activity title";
    activity.setTitle(newTitle);
    activityManager.updateActivity(activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + newTitle, newTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());
  }

  /**
   * Unit Test for:
   * <p>
   * {@link ActivityManager#deleteActivity(org.exoplatform.social.core.activity.model.ExoSocialActivity)}
   * 
   * @throws Exception
   */
  public void testDeleteActivity() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = activityManager.getActivity(activity.getId());

    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());

    activityManager.deleteActivity(activity);
  }

  public void testIsActivityExists() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    assertTrue(activityManager.isActivityExists(activity.getId()));

    activity = activityManager.getActivity(activity.getId());
    activityManager.deleteActivity(activity);

    assertFalse(activityManager.isActivityExists(activity.getId()));
  }

  /**
   * Test {@link ActivityManager#deleteActivity(String)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3
   */
  public void testDeleteActivityWithId() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    activity = activityManager.getActivity(activity.getId());

    assertNotNull("activity must not be null", activity);
    assertEquals("activity.getTitle() must return: " + activityTitle, activityTitle, activity.getTitle());
    assertEquals("activity.getUserId() must return: " + userId, userId, activity.getUserId());

    activityManager.deleteActivity(activity.getId());
  }

  /**
   * Test
   * {@link ActivityManager#saveComment(ExoSocialActivity, ExoSocialActivity)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3
   */
  public void testSaveSubComment() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    String commentTitle = "Comment title";

    // demo comments on john's activity
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle(commentTitle);
    comment.setUserId(demoIdentity.getId());
    activityManager.saveComment(activity, comment);
    assertEquals(activity.getId(), comment.getParentId());

    assertTrue(StringUtils.isNotBlank(comment.getId()));

    ExoSocialActivity subComment = new ExoSocialActivityImpl();
    subComment.setTitle(commentTitle);
    subComment.setUserId(maryIdentity.getId());
    subComment.setParentCommentId(comment.getId());
    activityManager.saveComment(activity, subComment);
    assertEquals(activity.getId(), subComment.getParentId());
    assertEquals(comment.getId(), subComment.getParentCommentId());
    assertNotNull(subComment.getId());

    List<ExoSocialActivity> subComments = activityManager.getSubComments(comment);
    assertEquals(1, subComments.size());
    assertEquals(subComment.getId(), subComments.get(0).getId());

    ExoSocialActivity gotParentActivity = activityManager.getParentActivity(subComment);
    assertNotNull(gotParentActivity);
    assertEquals(activity.getId(), gotParentActivity.getId());
    String[] replyToIds = gotParentActivity.getReplyToId();
    assertEquals(2, replyToIds.length);
    for (String replyToId : replyToIds) {
      assertTrue(replyToId.equals(comment.getId()) || replyToId.equals(subComment.getId()));
    }
  }

  /**
   * Test {@link ActivityManager#getCommentsWithListAccess(ExoSocialActivity)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3
   */
  public void testGetCommentsWithListAccess() throws Exception {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("demo activity");
    demoActivity.setUserId(demoActivity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    int total = 10;

    for (int i = 0; i < total; i++) {
      ExoSocialActivity maryComment = new ExoSocialActivityImpl();
      maryComment.setUserId(maryIdentity.getId());
      maryComment.setTitle("mary comment");
      activityManager.saveComment(demoActivity, maryComment);
    }

    RealtimeListAccess<ExoSocialActivity> maryComments = activityManager.getCommentsWithListAccess(demoActivity);
    assertNotNull("maryComments must not be null", maryComments);
    assertEquals("maryComments.getSize() must return: 10", total, maryComments.getSize());

  }

  /**
   * Test {@link ActivityManager#getCommentsWithListAccess(ExoSocialActivity)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3
   */
  public void testGetCommentsAndSubCommentsWithListAccess() throws Exception {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("demo activity");
    demoActivity.setUserId(demoActivity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    int total = 10;
    int totalWithSubComments = total + total * total;

    for (int i = 0; i < total; i++) {
      ExoSocialActivity maryComment = new ExoSocialActivityImpl();
      maryComment.setUserId(maryIdentity.getId());
      maryComment.setTitle("mary comment");
      activityManager.saveComment(demoActivity, maryComment);
      for (int j = 0; j < total; j++) {
        ExoSocialActivity johnComment = new ExoSocialActivityImpl();
        johnComment.setUserId(johnIdentity.getId());
        johnComment.setTitle("john comment" + i + j);
        johnComment.setParentCommentId(maryComment.getId());
        waitForNextMillisecond();
        activityManager.saveComment(demoActivity, johnComment);
      }
    }

    RealtimeListAccess<ExoSocialActivity> maryComments = activityManager.getCommentsWithListAccess(demoActivity);
    assertNotNull("maryComments must not be null", maryComments);
    assertEquals("maryComments.getSize() must return: 10", total, maryComments.getSize());

    RealtimeListAccess<ExoSocialActivity> comments = activityManager.getCommentsWithListAccess(demoActivity, true);
    assertNotNull("comments must not be null", comments);
    assertEquals("comments.getSize() must return: 10", total, comments.getSize());

    ExoSocialActivity[] commentsArray = comments.load(0, total);
    assertEquals("commentsArray.length must return: 110", totalWithSubComments, commentsArray.length);
    int index = 0;
    for (int i = 0; i < total; i++) {
      ExoSocialActivity maryComment = commentsArray[index++];
      assertEquals("Title of comment should be 'mary comment', iteration = " + i, "mary comment", maryComment.getTitle());
      for (int j = 0; j < total; j++) {
        ExoSocialActivity johnComment = commentsArray[index++];
        assertEquals("Title of comment should be 'john comment " + i + j + "'", "john comment" + i + j, johnComment.getTitle());
      }
    }
  }

  /**
   * Test
   * {@link ActivityManager#getCommentsWithListAccess(ExoSocialActivity, boolean, boolean)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3
   */
  public void testGetCommentsAndSubCommentsWithListAccessDescending() throws Exception {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("demo activity");
    demoActivity.setUserId(demoActivity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    int total = 10;
    int totalWithSubComments = total + total * total;

    for (int i = 0; i < total; i++) {
      ExoSocialActivity maryComment = new ExoSocialActivityImpl();
      maryComment.setUserId(maryIdentity.getId());
      maryComment.setTitle("mary comment");
      activityManager.saveComment(demoActivity, maryComment);
      for (int j = 0; j < total; j++) {
        ExoSocialActivity johnComment = new ExoSocialActivityImpl();
        johnComment.setUserId(johnIdentity.getId());
        johnComment.setTitle("john comment" + i + j);
        johnComment.setParentCommentId(maryComment.getId());
        waitForNextMillisecond();
        activityManager.saveComment(demoActivity, johnComment);
      }
    }

    RealtimeListAccess<ExoSocialActivity> maryComments = activityManager.getCommentsWithListAccess(demoActivity);
    assertNotNull("maryComments must not be null", maryComments);
    assertEquals("maryComments.getSize() must return: 10", total, maryComments.getSize());

    RealtimeListAccess<ExoSocialActivity> comments = activityManager.getCommentsWithListAccess(demoActivity, true, true);
    assertNotNull("comments must not be null", comments);
    assertEquals("comments.getSize() must return: 10", total, comments.getSize());

    ExoSocialActivity[] commentsArray = comments.load(0, total);
    assertEquals("commentsArray.length must return: 110", totalWithSubComments, commentsArray.length);
    int index = 0;
    for (int i = 0; i < total; i++) {
      ExoSocialActivity maryComment = commentsArray[index++];
      assertEquals("Title of comment should be 'mary comment', iteration = " + (total - i - 1),
                   "mary comment",
                   maryComment.getTitle());
      for (int j = 0; j < total; j++) {
        ExoSocialActivity johnComment = commentsArray[index++];
        assertEquals("Title of comment should be 'john comment " + (total - i - 1) + j + "'",
                     "john comment" + (total - i - 1) + j,
                     johnComment.getTitle());
      }
    }
  }

  /**
   * Test {@link ActivityManager#saveLike(ExoSocialActivity, Identity)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3s
   */
  public void testSaveLike() throws Exception {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("&\"demo activity");
    demoActivity.setUserId(demoActivity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds() must return: 0",
                 0,
                 demoActivity.getLikeIdentityIds().length);

    activityManager.saveLike(demoActivity, johnIdentity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds().length must return: 1", 1, demoActivity.getLikeIdentityIds().length);
    assertEquals("&amp;&#34;demo activity", demoActivity.getTitle());
  }

  /**
   * Test {@link ActivityManager#saveLike(ExoSocialActivity, Identity)} for case
   * not change the template param after liked.
   * 
   * @throws Exception
   * @since 4.0.5
   */
  public void testSaveLikeNotChangeTemplateParam() throws Exception {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("title");
    demoActivity.setUserId(demoActivity.getId());

    Map<String, String> templateParams = new HashMap<String, String>();
    templateParams.put("link", "http://exoplatform.com?test=<script>");
    demoActivity.setTemplateParams(templateParams);

    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds() must return: 0",
                 0,
                 demoActivity.getLikeIdentityIds().length);

    activityManager.saveLike(demoActivity, johnIdentity);

    ExoSocialActivity likedActivity = activityManager.getActivity(demoActivity.getId());

    assertEquals(1, likedActivity.getLikeIdentityIds().length);
    assertEquals(templateParams.get("link"), likedActivity.getTemplateParams().get("link"));
  }

  /**
   * Test {@link ActivityManager#deleteLike(ExoSocialActivity, Identity)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3
   */
  public void testDeleteLike() throws Exception {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("demo activity");
    demoActivity.setUserId(demoActivity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds() must return: 0",
                 0,
                 demoActivity.getLikeIdentityIds().length);

    activityManager.saveLike(demoActivity, johnIdentity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds().length must return: 1", 1, demoActivity.getLikeIdentityIds().length);

    activityManager.deleteLike(demoActivity, johnIdentity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds().length must return: 0", 0, demoActivity.getLikeIdentityIds().length);

    activityManager.deleteLike(demoActivity, maryIdentity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds().length must return: 0", 0, demoActivity.getLikeIdentityIds().length);

    activityManager.deleteLike(demoActivity, rootIdentity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    assertEquals("demoActivity.getLikeIdentityIds().length must return: 0", 0, demoActivity.getLikeIdentityIds().length);
  }

  /**
   * Test {@link ActivityManager#deleteLike(ExoSocialActivity, Identity)} for
   * case not change the template param after liked.
   * 
   * @throws Exception
   * @since 4.0.5
   */
  public void testDeleteLikeNotChangeTemplateParam() throws Exception {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("title");
    demoActivity.setUserId(demoActivity.getId());

    Map<String, String> templateParams = new HashMap<String, String>();
    templateParams.put("link", "http://exoplatform.com?test=<script>");
    demoActivity.setTemplateParams(templateParams);

    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    activityManager.saveLike(demoActivity, johnIdentity);
    ExoSocialActivity likedActivity = activityManager.getActivity(demoActivity.getId());

    assertEquals(1, likedActivity.getLikeIdentityIds().length);

    demoActivity = activityManager.getActivity(demoActivity.getId());
    activityManager.deleteLike(demoActivity, johnIdentity);
    ExoSocialActivity deleteLikeActivity = activityManager.getActivity(demoActivity.getId());

    assertEquals(0, deleteLikeActivity.getLikeIdentityIds().length);
    assertEquals(templateParams.get("link"), deleteLikeActivity.getTemplateParams().get("link"));
  }

  /**
   * Test {@link ActivityManager#getActivitiesWithListAccess(Identity)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3
   */
  public void testGetActivitiesWithListAccess() throws Exception {
    int total = 10;
    for (int i = 0; i < total; i++) {
      ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
      demoActivity.setTitle("demo activity");
      demoActivity.setUserId(demoActivity.getId());
      activityManager.saveActivityNoReturn(demoIdentity, demoActivity);
    }

    RealtimeListAccess<ExoSocialActivity> demoListAccess = activityManager.getActivitiesWithListAccess(demoIdentity);
    assertNotNull("demoListAccess must not be null", demoListAccess);
    assertEquals("demoListAccess.getSize() must return: 10", 10, demoListAccess.getSize());
  }

  public void testGetActivitiesOfUserSpacesWithListAccess() throws Exception {
    Space space = this.getSpaceInstance(0);
    Identity spaceIdentity = this.identityManager.getOrCreateIdentity(SpaceIdentityProvider.NAME, space.getPrettyName(), false);

    int totalNumber = 10;

    // demo posts activities to space
    for (int i = 0; i < totalNumber; i++) {
      ExoSocialActivity activity = new ExoSocialActivityImpl();
      activity.setTitle("activity title " + i);
      activity.setUserId(demoIdentity.getId());
      activityManager.saveActivityNoReturn(spaceIdentity, activity);
    }

    space = spaceService.getSpaceById(space.getId());
    assertNotNull("space must not be null", space);
    assertEquals("space.getDisplayName() must return: my space 0", "my space 0", space.getDisplayName());
    assertEquals("space.getDescription() must return: add new space 0", "add new space 0", space.getDescription());

    RealtimeListAccess<ExoSocialActivity> demoActivities = activityManager.getActivitiesOfUserSpacesWithListAccess(demoIdentity);
    assertNotNull("demoActivities must not be null", demoActivities);
    assertEquals("demoActivities.getSize() must return: 10", 10, demoActivities.getSize());

    Space space2 = this.getSpaceInstance(1);
    Identity spaceIdentity2 = this.identityManager.getOrCreateIdentity(SpaceIdentityProvider.NAME, space2.getPrettyName(), false);

    // demo posts activities to space2
    for (int i = 0; i < totalNumber; i++) {
      ExoSocialActivity activity = new ExoSocialActivityImpl();
      activity.setTitle("activity title " + i);
      activity.setUserId(demoIdentity.getId());
      activityManager.saveActivityNoReturn(spaceIdentity2, activity);
    }

    space2 = spaceService.getSpaceById(space2.getId());
    assertNotNull("space2 must not be null", space2);
    assertEquals("space2.getDisplayName() must return: my space 1", "my space 1", space2.getDisplayName());
    assertEquals("space2.getDescription() must return: add new space 1", "add new space 1", space2.getDescription());

    demoActivities = activityManager.getActivitiesOfUserSpacesWithListAccess(demoIdentity);
    assertNotNull("demoActivities must not be null", demoActivities);
    assertEquals("demoActivities.getSize() must return: 20", 20, demoActivities.getSize());

    demoActivities = activityManager.getActivitiesOfUserSpacesWithListAccess(maryIdentity);
    assertNotNull("demoActivities must not be null", demoActivities);
    assertEquals("demoActivities.getSize() must return: 0", 0, demoActivities.getSize());

  }

  public void testGetActivityFeedWithListAccess() throws Exception {
    populateActivityMass(demoIdentity, 3);
    populateActivityMass(maryIdentity, 3);
    populateActivityMass(johnIdentity, 2);

    Space space = this.getSpaceInstance(0);
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    populateActivityMass(spaceIdentity, 5);

    RealtimeListAccess<ExoSocialActivity> demoActivityFeed = activityManager.getActivityFeedWithListAccess(demoIdentity);
    assertEquals("demoActivityFeed.getSize() must be 8", 8, demoActivityFeed.getSize());
    assertEquals(8, demoActivityFeed.load(0, 10).length);

    relationshipManager.delete(new Relationship(demoIdentity, maryIdentity));
    restartTransaction();

    relationshipManager.inviteToConnect(demoIdentity, maryIdentity);
    restartTransaction();
    assertEquals(8, activityManager.getActivityFeedWithListAccess(demoIdentity).getSize());

    relationshipManager.confirm(demoIdentity, maryIdentity);
    restartTransaction();

    // The feed pages one row per activity and date, and load(5, 15) counts 10 only when demo's relationship activity holds two:
    // confirm() saves it and raises it by a comment in the same burst, so comment on it again once the clock has moved
    ExoSocialActivity relationshipActivity =
        activityManager.getActivitiesWithListAccess(demoIdentity)
                       .loadAsList(0, 10)
                       .stream()
                       .filter(a -> RelationshipPublisher.USER_ACTIVITIES_FOR_RELATIONSHIP.equals(a.getType()))
                       .findFirst()
                       .orElseThrow();
    assertEquals("confirm() should comment the relationship activity",
                 1,
                 activityManager.getCommentsWithListAccess(relationshipActivity).getSize());
    ExoSocialActivity raisingComment = new ExoSocialActivityImpl();
    raisingComment.setTitle("demo comment");
    raisingComment.setUserId(demoIdentity.getId());
    waitForNextMillisecond();
    activityManager.saveComment(relationshipActivity, raisingComment);
    restartTransaction();

    // add 1 activity to make sure cache is updated
    populateActivityMass(demoIdentity, 1);

    demoActivityFeed = activityManager.getActivityFeedWithListAccess(demoIdentity);
    assertEquals(14, demoActivityFeed.getSize());
    assertEquals(14, demoActivityFeed.load(0, 15).length);
    assertEquals(10, demoActivityFeed.load(5, 15).length);

    RealtimeListAccess<ExoSocialActivity> maryActivityFeed = activityManager.getActivityFeedWithListAccess(maryIdentity);
    assertEquals(9, maryActivityFeed.getSize());
    assertEquals(9, maryActivityFeed.load(0, 10).length);

    // Create demo's activity on space
    createActivityToOtherIdentity(demoIdentity, spaceIdentity, 5);

    // after that the feed of demo with have 16
    demoActivityFeed = activityManager.getActivityFeedWithListAccess(demoIdentity);
    assertEquals(19, demoActivityFeed.getSize());

    // demo's Space feed must be be 10
    RealtimeListAccess<ExoSocialActivity> demoActivitiesSpaceFeed = activityManager.getActivitiesOfUserSpacesWithListAccess(demoIdentity);
    assertEquals(10, demoActivitiesSpaceFeed.getSize());
    assertEquals(10, demoActivitiesSpaceFeed.load(0, 10).length);

    // the feed of mary must be the same because mary not the member of space
    maryActivityFeed = activityManager.getActivityFeedWithListAccess(maryIdentity);
    assertEquals(9, maryActivityFeed.getSize());

    // john not friend of demo but member of space
    RealtimeListAccess<ExoSocialActivity> johnSpaceActivitiesFeed = activityManager.getActivitiesOfUserSpacesWithListAccess(johnIdentity);
    assertEquals(10, johnSpaceActivitiesFeed.getSize());
  }

  @SneakyThrows
  public void testGetActivityByStreamTypeWithListAccess() throws ObjectAlreadyExistsException {
    populateActivityMass(demoIdentity, 1);
    populateActivityMass(maryIdentity, 2);
    populateActivityMass(johnIdentity, 3);

    Space space = getSpaceInstance(1);
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    populateActivityMass(spaceIdentity, 4);

    Space space1 = getSpaceInstance(2);
    Identity space1Identity = identityManager.getOrCreateSpaceIdentity(space1.getPrettyName());
    populateActivityMass(space1Identity, 3);

    FavoriteService favoriteService = ExoContainerContext.getService(FavoriteService.class);
    Favorite favoriteSpace = new Favorite(Space.DEFAULT_SPACE_METADATA_OBJECT_TYPE,
                                          space.getId(),
                                          null,
                                          Long.parseLong(demoIdentity.getId()));
    favoriteService.createFavorite(favoriteSpace);
    String demoActivityId = activityManager.getActivitiesWithListAccess(demoIdentity).load(0, 1)[0].getId();
    Favorite favoriteActivity = new Favorite(ExoSocialActivityImpl.DEFAULT_ACTIVITY_METADATA_OBJECT_TYPE,
                                             demoActivityId,
                                             null,
                                             Long.parseLong(demoIdentity.getId()));
    favoriteService.createFavorite(favoriteActivity);

    // Get my posted activities
    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.USER_STREAM);
    RealtimeListAccess<ExoSocialActivity> streamTypeActivities =
                                                               activityManager.getActivitiesByFilterWithListAccess(demoIdentity,
                                                                                                                   activityFilter);
    assertEquals(1, streamTypeActivities.load(0, 10).length);

    // Get favorite activities
    activityFilter.setStreamType(ActivityStreamType.USER_FAVORITE_STREAM);
    streamTypeActivities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(1, streamTypeActivities.getSize());

    // Get manage spaces activities
    activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.MANAGE_SPACES_STREAM);
    streamTypeActivities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(7, streamTypeActivities.load(0, 10).length);

    // Get favorite space activities
    activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.FAVORITE_SPACES_STREAM);
    streamTypeActivities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertEquals(4, streamTypeActivities.load(0, 10).length);
  }

  @SneakyThrows
  public void testGetFavoriteActivityOfSpecificMetadataObject() {
    // Activity redirecting its Metadata facts to a specific object
    String metadataObjectType = "testContent";
    String metadataObjectId = "5";
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("content activity");
    activity.setUserId(demoIdentity.getId());
    activity.setMetadataObjectType(metadataObjectType);
    activity.setMetadataObjectId(metadataObjectId);
    activityManager.saveActivityNoReturn(demoIdentity, activity);
    restartTransaction();

    // Favorite stored against the specific object, as the favorite button of
    // such an activity does
    FavoriteService favoriteService = ExoContainerContext.getService(FavoriteService.class);
    favoriteService.createFavorite(new Favorite(metadataObjectType,
                                                metadataObjectId,
                                                null,
                                                Long.parseLong(demoIdentity.getId())));

    ActivityFilter activityFilter = new ActivityFilter();
    activityFilter.setStreamType(ActivityStreamType.USER_FAVORITE_STREAM);

    // No ActivityTypePlugin declaring the Metadata Object Type: the favorite
    // resolves to no activity and doesn't break the listing
    RealtimeListAccess<ExoSocialActivity> favoriteActivities =
                                                             activityManager.getActivitiesByFilterWithListAccess(demoIdentity,
                                                                                                                 activityFilter);
    String activityId = activity.getId();
    assertFalse(Arrays.stream(favoriteActivities.load(0, 10)).anyMatch(favorite -> activityId.equals(favorite.getId())));

    // Register the ActivityTypePlugin resolving the specific objects to their
    // displaying activities. The plugin registry has
    // no removal API, thus the plugin (with its test-specific activity &
    // Metadata Object types) stays registered in the shared container for the
    // whole suite.
    Map<String, String> activityIdsByObjectId = new HashMap<>();
    activityIdsByObjectId.put(metadataObjectId, activityId);
    InitParams initParams = new InitParams();
    ValueParam typeParam = new ValueParam();
    typeParam.setName(ActivityTypePlugin.ACTIVITY_TYPE_PARAM);
    typeParam.setValue("testContentActivityType");
    initParams.addParameter(typeParam);
    activityManager.addActivityTypePlugin(new ActivityTypePlugin(initParams) {
      @Override
      public String getMetadataObjectType() {
        return metadataObjectType;
      }

      @Override
      public List<String> getActivityIds(List<String> metadataObjectIds) {
        return metadataObjectIds.stream().map(activityIdsByObjectId::get).filter(StringUtils::isNotBlank).toList();
      }
    });

    favoriteActivities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    assertTrue(Arrays.stream(favoriteActivities.load(0, 10)).anyMatch(favorite -> activityId.equals(favorite.getId())));

    // Space-filtered favorite activities: only the favorites carrying the
    // space id are returned
    Space space = getSpaceInstance(18);
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    String spaceMetadataObjectId = "6";
    ExoSocialActivity spaceActivity = new ExoSocialActivityImpl();
    spaceActivity.setTitle("space content activity");
    spaceActivity.setUserId(demoIdentity.getId());
    spaceActivity.setMetadataObjectType(metadataObjectType);
    spaceActivity.setMetadataObjectId(spaceMetadataObjectId);
    activityManager.saveActivityNoReturn(spaceIdentity, spaceActivity);
    restartTransaction();

    String spaceActivityId = spaceActivity.getId();
    activityIdsByObjectId.put(spaceMetadataObjectId, spaceActivityId);
    favoriteService.createFavorite(new Favorite(metadataObjectType,
                                                spaceMetadataObjectId,
                                                null,
                                                Long.parseLong(demoIdentity.getId()),
                                                Long.parseLong(space.getId())));

    activityFilter.setSpaceIdentityId(Long.parseLong(spaceIdentity.getId()));
    favoriteActivities = activityManager.getActivitiesByFilterWithListAccess(demoIdentity, activityFilter);
    ExoSocialActivity[] spaceFavoriteActivities = favoriteActivities.load(0, 10);
    assertTrue(Arrays.stream(spaceFavoriteActivities).anyMatch(favorite -> spaceActivityId.equals(favorite.getId())));
    assertFalse(Arrays.stream(spaceFavoriteActivities).anyMatch(favorite -> activityId.equals(favorite.getId())));
  }

  public void testLoadMoreActivities() throws Exception {
    this.populateActivityMass(demoIdentity, 30);
    RealtimeListAccess<ExoSocialActivity> demoActivityFeed = activityManager.getActivityFeedWithListAccess(demoIdentity);
    assertEquals(30, demoActivityFeed.getSize());
    assertEquals(10, demoActivityFeed.load(0, 10).length);
    assertEquals(20, demoActivityFeed.load(0, 20).length);
    assertEquals(10, demoActivityFeed.load(20, 10).length);
    assertEquals(15, demoActivityFeed.load(15, 20).length);
  }

  /**
   * @throws ActivityStorageException
   */
  public void testGetComments() throws ActivityStorageException {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("blah blah");
    activityManager.saveActivityNoReturn(rootIdentity, activity);

    List<ExoSocialActivity> comments = new ArrayList<ExoSocialActivity>();
    for (int i = 0; i < 3; i++) {
      ExoSocialActivity comment = new ExoSocialActivityImpl();
      comment.setTitle("comment " + i);
      comment.setUserId(rootIdentity.getId());
      waitForNextMillisecond();
      activityManager.saveComment(activity, comment);
      assertNotNull("comment.getId() must not be null", comment.getId());

      comments.add(comment);
    }
    restartTransaction();

    RealtimeListAccess<ExoSocialActivity> listAccess = activityManager.getCommentsWithListAccess(activity);
    assertEquals(3, listAccess.getSize());
    List<ExoSocialActivity> listComments = listAccess.loadAsList(0, 5);
    assertEquals(3, listComments.size());
    assertEquals("comment 0", listComments.get(0).getTitle());
    assertEquals("comment 1", listComments.get(1).getTitle());
    assertEquals("comment 2", listComments.get(2).getTitle());

    ExoSocialActivity assertActivity = activityManager.getActivity(activity.getId());
    String[] commentIds = assertActivity.getReplyToId();
    for (int i = 1; i < commentIds.length; i++) {
      assertEquals(comments.get(i - 1).getId(), commentIds[i - 1]);
    }
  }

  /**
   * Unit Test for:
   * <p>
   * {@link ActivityManager#getActivitiesOfConnections(Identity)}
   * 
   * @throws Exception
   */
  public void testGetActivitiesOfConnections() throws Exception {
    this.populateActivityMass(johnIdentity, 10);

    ListAccess<ExoSocialActivity> demoConnectionActivities =
                                                           activityManager.getActivitiesOfConnectionsWithListAccess(demoIdentity);
    assertEquals(0, demoConnectionActivities.load(0, 20).length);
    assertEquals(0, demoConnectionActivities.getSize());

    relationshipManager.inviteToConnect(demoIdentity, johnIdentity);
    relationshipManager.confirm(johnIdentity, demoIdentity);
    restartTransaction();

    // add 1 activity to make sure cache is updated
    this.populateActivityMass(johnIdentity, 1);

    demoConnectionActivities = activityManager.getActivitiesOfConnectionsWithListAccess(demoIdentity);
    assertEquals(12, demoConnectionActivities.load(0, 20).length);
    assertEquals(12, demoConnectionActivities.getSize());

    populateActivityMass(maryIdentity, 10);

    relationshipManager.inviteToConnect(demoIdentity, maryIdentity);
    relationshipManager.confirm(maryIdentity, demoIdentity);
    restartTransaction();

    // add 1 activity to make sure cache is updated
    this.populateActivityMass(maryIdentity, 1);

    demoConnectionActivities = activityManager.getActivitiesOfConnectionsWithListAccess(demoIdentity);
    assertEquals(24, demoConnectionActivities.load(0, 30).length);
    assertEquals(24, demoConnectionActivities.getSize());
  }

  public void testGetActivitiesOfConnectionswithOffsetLimit() {
    this.populateActivityMass(johnIdentity, 10);

    RealtimeListAccess<ExoSocialActivity> demoConnectionActivities =
                                                                   activityManager.getActivitiesOfConnectionsWithListAccess(demoIdentity);
    assertNotNull("demoConnectionActivities must not be null", demoConnectionActivities.load(0, 20));
    assertEquals("demoConnectionActivities.size() must return: 0", 0, demoConnectionActivities.getSize());

    Relationship demoJohnRelationship = relationshipManager.inviteToConnect(demoIdentity, johnIdentity);
    relationshipManager.confirm(demoIdentity, johnIdentity);
    restartTransaction();

    // add 1 activity to make sure cache is updated
    populateActivityMass(johnIdentity, 1);

    demoConnectionActivities = activityManager.getActivitiesOfConnectionsWithListAccess(demoIdentity);
    assertEquals(12, demoConnectionActivities.load(0, 20).length);

    demoConnectionActivities = activityManager.getActivitiesOfConnectionsWithListAccess(demoIdentity);
    assertEquals(12, demoConnectionActivities.getSize());

    populateActivityMass(maryIdentity, 10);

    Relationship demoMaryRelationship = relationshipManager.inviteToConnect(demoIdentity, maryIdentity);
    relationshipManager.confirm(demoIdentity, maryIdentity);
    restartTransaction();

    // add 1 activity to make sure cache is updated
    populateActivityMass(maryIdentity, 1);

    demoConnectionActivities = activityManager.getActivitiesOfConnectionsWithListAccess(demoIdentity);
    assertEquals(24, demoConnectionActivities.load(0, 30).length);
    assertEquals(24, demoConnectionActivities.getSize());

    relationshipManager.delete(demoJohnRelationship);
    relationshipManager.delete(demoMaryRelationship);
  }

  public void testRemoveLikeSubComment() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("hello");
    activity.setUserId(rootIdentity.getId());
    activityManager.saveActivityNoReturn(rootIdentity, activity);

    // demo comment on root's activity
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("demo comment");
    comment.setUserId(demoIdentity.getId());
    activityManager.saveComment(activity, comment);

    // mary reply on demo's comment
    ExoSocialActivity commentReply = new ExoSocialActivityImpl();
    commentReply.setTitle("mary comment reply");
    commentReply.setUserId(maryIdentity.getId());
    commentReply.setParentCommentId(comment.getId());
    activityManager.saveComment(activity, commentReply);

    // check feed of demo
    RealtimeListAccess<ExoSocialActivity> demoActivities = activityManager.getActivityFeedWithListAccess(demoIdentity);
    assertEquals(1, demoActivities.getSize());
    assertEquals(1, demoActivities.load(0, 10).length);

    // check feed of mary
    RealtimeListAccess<ExoSocialActivity> maryActivities = activityManager.getActivityFeedWithListAccess(maryIdentity);
    assertEquals(1, maryActivities.getSize());
    assertEquals(1, maryActivities.load(0, 10).length);

    // check my activities of demo
    demoActivities = activityManager.getActivitiesWithListAccess(demoIdentity);
    assertEquals(1, demoActivities.getSize());
    assertEquals(1, demoActivities.load(0, 10).length);

    // check my activities of mary
    maryActivities = activityManager.getActivitiesWithListAccess(maryIdentity);
    assertEquals(1, maryActivities.getSize());
    assertEquals(1, maryActivities.load(0, 10).length);

    RealtimeListAccess<ExoSocialActivity> johnActivities = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals(0, johnActivities.getSize());
    assertEquals(0, johnActivities.load(0, 10).length);

    // john like mary comment
    activityManager.saveLike(commentReply, johnIdentity);

    johnActivities = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals(1, johnActivities.getSize());
    assertEquals(1, johnActivities.load(0, 10).length);

    activityManager.deleteLike(commentReply, johnIdentity);

    // check my activities of demo
    johnActivities = activityManager.getActivitiesWithListAccess(johnIdentity);
    assertEquals(0, johnActivities.getSize());
    assertEquals(0, johnActivities.load(0, 10).length);
  }

  /**
   * Test {@link ActivityManager#getActivitiesCount(Identity)}
   * 
   * @throws Exception
   * @since 1.2.0-Beta3
   */
  public void testGetActivitiesCount() throws Exception {
    int count = activityManager.getActivitiesWithListAccess(rootIdentity).getSize();
    assertEquals("count must be: 0", 0, count);

    populateActivityMass(rootIdentity, 30);
    count = activityManager.getActivitiesWithListAccess(rootIdentity).getSize();
    assertEquals("count must be: 30", 30, count);
  }

  public void testSaveManyComments() throws Exception {
    ExoSocialActivity demoActivity = new ExoSocialActivityImpl();
    demoActivity.setTitle("demo activity");
    demoActivity.setUserId(demoActivity.getId());
    activityManager.saveActivityNoReturn(demoIdentity, demoActivity);

    // john comments on demo's activity
    ExoSocialActivity comment1 = new ExoSocialActivityImpl();
    comment1.setTitle("john comment 1");
    comment1.setUserId(johnIdentity.getId());
    activityManager.saveComment(demoActivity, comment1);

    ListAccess<ExoSocialActivity> listAccess = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals(1, listAccess.getSize());
    assertEquals(1, listAccess.load(0, 10).length);

    ExoSocialActivity comment2 = new ExoSocialActivityImpl();
    comment2.setTitle("john comment 2");
    comment2.setUserId(johnIdentity.getId());
    activityManager.saveComment(demoActivity, comment2);

    listAccess = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals(1, listAccess.getSize());
    assertEquals(1, listAccess.load(0, 10).length);
  }

  public void testGetLastIdenties() throws Exception {
    Mockito.when(mockProfileSearch.search(Mockito.nullable(Identity.class),
                                          Mockito.nullable(ProfileFilter.class),
                                          Mockito.nullable(Type.class),
                                          Mockito.anyLong(),
                                          Mockito.anyLong()))
           .thenReturn(Arrays.asList(paulIdentity.getId()))
           .thenReturn(Arrays.asList(paulIdentity.getId()))
           .thenReturn(Arrays.asList(paulIdentity.getId(),
                                     jameIdentity.getId(),
                                     raulIdentity.getId(),
                                     ghostIdentity.getId(),
                                     demoIdentity.getId()));
    List<Identity> lastIds = identityManager.getLastIdentities(1);
    assertEquals(1, lastIds.size());
    Identity id1 = lastIds.get(0);
    lastIds = identityManager.getLastIdentities(1);
    assertEquals(1, lastIds.size());
    assertEquals(id1, lastIds.get(0));
    lastIds = identityManager.getLastIdentities(5);
    assertEquals(5, lastIds.size());
    assertEquals(id1, lastIds.get(0));
    OrganizationService os = (OrganizationService) getContainer().getComponentInstanceOfType(OrganizationService.class);
    User user1 = os.getUserHandler().createUserInstance("newId1");
    os.getUserHandler().createUser(user1, false);
    Identity newId1 = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "newId1", false);

    Mockito.when(mockProfileSearch.search(Mockito.nullable(Identity.class),
                                          Mockito.nullable(ProfileFilter.class),
                                          Mockito.nullable(Relationship.Type.class),
                                          Mockito.anyLong(),
                                          Mockito.anyLong()))
           .thenReturn(Arrays.asList(newId1.getId()))
           .thenReturn(Arrays.asList(paulIdentity.getId()));

    lastIds = identityManager.getLastIdentities(1);
    assertEquals(1, lastIds.size());
    assertEquals(newId1, lastIds.get(0));
    identityManager.deleteIdentity(newId1);
    assertTrue(identityManager.getIdentity(newId1.getId(), false).isDeleted());
    lastIds = identityManager.getLastIdentities(1);
    assertEquals(1, lastIds.size());
    assertEquals(id1, lastIds.get(0));
    User user2 = os.getUserHandler().createUserInstance("newId2");
    os.getUserHandler().createUser(user2, false);
    Identity newId2 = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "newId2", true);

    Mockito.when(mockProfileSearch.search(Mockito.nullable(Identity.class),
                                          Mockito.nullable(ProfileFilter.class),
                                          Mockito.nullable(Relationship.Type.class),
                                          Mockito.anyLong(),
                                          Mockito.anyLong()))
           .thenReturn(Arrays.asList(newId2.getId(),
                                     paulIdentity.getId(),
                                     jameIdentity.getId(),
                                     raulIdentity.getId(),
                                     ghostIdentity.getId()))
           .thenReturn(Arrays.asList(paulIdentity.getId(),
                                     jameIdentity.getId(),
                                     raulIdentity.getId(),
                                     ghostIdentity.getId(),
                                     demoIdentity.getId()));

    lastIds = identityManager.getLastIdentities(5);
    assertEquals(5, lastIds.size());
    assertEquals(newId2, lastIds.get(0));
    identityManager.deleteIdentity(newId2);
    assertTrue(identityManager.getIdentity(newId2.getId(), true).isDeleted());
    lastIds = identityManager.getLastIdentities(5);
    assertEquals(5, lastIds.size());
    assertEquals(id1, lastIds.get(0));

    newId1 = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "newId1", false);
    newId2 = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "newId2", true);

    Mockito.when(mockProfileSearch.search(Mockito.nullable(Identity.class),
                                          Mockito.nullable(ProfileFilter.class),
                                          Mockito.nullable(Relationship.Type.class),
                                          Mockito.anyLong(),
                                          Mockito.anyLong()))
           .thenReturn(Arrays.asList(newId2.getId()))
           .thenReturn(Arrays.asList(newId2.getId(), newId1.getId()))
           .thenReturn(Arrays.asList(newId2.getId()))
           .thenReturn(Arrays.asList(newId2.getId(), paulIdentity.getId()))
           .thenReturn(Arrays.asList(paulIdentity.getId()));

    lastIds = identityManager.getLastIdentities(1);
    assertEquals(1, lastIds.size());
    assertEquals(newId2, lastIds.get(0));
    lastIds = identityManager.getLastIdentities(2);
    assertEquals(2, lastIds.size());
    assertEquals(newId2, lastIds.get(0));
    assertEquals(newId1, lastIds.get(1));
    identityManager.deleteIdentity(newId1);
    os.getUserHandler().removeUser("newId1", false);
    assertTrue(identityManager.getIdentity(newId1.getId(), true).isDeleted());
    lastIds = identityManager.getLastIdentities(1);
    assertEquals(1, lastIds.size());
    assertEquals(newId2, lastIds.get(0));
    lastIds = identityManager.getLastIdentities(2);
    assertEquals(2, lastIds.size());
    assertEquals(newId2, lastIds.get(0));
    assertFalse(newId1.equals(lastIds.get(1)));
    identityManager.deleteIdentity(newId2);
    os.getUserHandler().removeUser("newId2", false);
    assertTrue(identityManager.getIdentity(newId2.getId(), false).isDeleted());
    lastIds = identityManager.getLastIdentities(1);
    assertEquals(1, lastIds.size());
    assertEquals(id1, lastIds.get(0));
  }

  public void testMentionActivity() throws Exception {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("hello");
    activity.setUserId(rootIdentity.getId());
    activityManager.saveActivityNoReturn(rootIdentity, activity);

    ExoSocialActivity got = activityManager.getActivity(activity.getId());
    assertEquals(0, got.getMentionedIds().length);

    RealtimeListAccess<ExoSocialActivity> demoActivityFeed = activityManager.getActivityFeedWithListAccess(demoIdentity);
    assertEquals(0, demoActivityFeed.getSize());
    assertEquals(0, demoActivityFeed.load(0, 10).length);

    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("mary mention @demo @john");
    comment.setUserId(maryIdentity.getId());
    activityManager.saveComment(activity, comment);

    got = activityManager.getActivity(activity.getId());
    assertEquals(2, got.getMentionedIds().length);

    demoActivityFeed = activityManager.getActivityFeedWithListAccess(demoIdentity);
    assertEquals(1, demoActivityFeed.getSize());
    assertEquals(1, demoActivityFeed.load(0, 10).length);

    activityManager.deleteComment(activity, comment);

    got = activityManager.getActivity(activity.getId());
    assertEquals(0, got.getMentionedIds().length);

    demoActivityFeed = activityManager.getActivityFeedWithListAccess(demoIdentity);
    assertEquals(0, demoActivityFeed.getSize());
    assertEquals(0, demoActivityFeed.load(0, 10).length);
  }

  public void testSpaceRoleMention() throws Exception {
    Space space = this.getSpaceInstance(0);
    Identity spaceIdentity = this.identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    restartTransaction();

    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("hello @member:" + spaceIdentity.getId());
    activity.setUserId(rootIdentity.getId());
    activityManager.saveActivityNoReturn(spaceIdentity, activity);

    ExoSocialActivity got = activityManager.getActivity(activity.getId());
    assertEquals(space.getMembers().length, got.getMentionedIds().length);
    assertTrue(StringUtils.containsIgnoreCase(got.getTitle(), "member"));
    assertFalse(StringUtils.containsIgnoreCase(got.getTitle(), "@member"));

    activity = new ExoSocialActivityImpl();
    activity.setTitle("hello @manager:" + spaceIdentity.getId());
    activity.setUserId(rootIdentity.getId());
    activityManager.saveActivityNoReturn(spaceIdentity, activity);

    got = activityManager.getActivity(activity.getId());
    assertEquals(space.getManagers().length, got.getMentionedIds().length);
    assertTrue(StringUtils.containsIgnoreCase(got.getTitle(), "manager"));
    assertFalse(StringUtils.containsIgnoreCase(got.getTitle(), "@manager"));

    activity = new ExoSocialActivityImpl();
    activity.setTitle("hello @publisher:" + spaceIdentity.getId());
    activity.setUserId(maryIdentity.getId());
    activityManager.saveActivityNoReturn(spaceIdentity, activity);

    got = activityManager.getActivity(activity.getId());
    assertEquals(space.getPublishers().length, got.getMentionedIds().length);
    assertEquals(demoIdentity.getId(), got.getMentionedIds()[0]);
    assertTrue(StringUtils.containsIgnoreCase(got.getTitle(), "publisher"));
    assertFalse(StringUtils.containsIgnoreCase(got.getTitle(), "@publisher"));

    spaceService.addRedactor(space, "john");
    activity = new ExoSocialActivityImpl();
    activity.setTitle("hello @redactor:" + spaceIdentity.getId());
    activity.setUserId(rootIdentity.getId());
    activityManager.saveActivityNoReturn(spaceIdentity, activity);

    got = activityManager.getActivity(activity.getId());
    assertEquals(space.getRedactors().length, got.getMentionedIds().length);
    assertEquals(johnIdentity.getId(), got.getMentionedIds()[0]);
    assertTrue(StringUtils.containsIgnoreCase(got.getTitle(), "redactor"));
    assertFalse(StringUtils.containsIgnoreCase(got.getTitle(), "@redactor"));
  }

  /**
   * Control: an edit of the text replaces its mentions
   */
  public void testEditedTextReplacesMentions() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    activity.setTitle("hello @mary");
    activityManager.updateActivity(activity);

    assertMentions("An edit replaces the mentions", activity.getId(), "hello @mary", maryIdentity);
  }

  public void testLikeKeepsMentions() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    activityManager.saveLike(activity, maryIdentity);

    assertMentions("A like keeps the mentions", activity.getId(), "hello @demo", demoIdentity);
  }

  public void testDeleteLikeKeepsMentions() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    activityManager.saveLike(activity, maryIdentity);
    activityManager.deleteLike(activityManager.getActivity(activity.getId()), maryIdentity);

    assertMentions("Removing a like keeps the mentions", activity.getId(), "hello @demo", demoIdentity);
  }

  public void testAddedCategoryKeepsMentions() throws Exception {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    CategoryLinkModifiedListener listener = new CategoryLinkModifiedListener();
    FieldUtils.writeField(listener, "activityManager", activityManager, true);
    listener.onEvent(new Event<>(CategoryLinkService.EVENT_CATEGORY_LINK_ADDED,
                                 5L,
                                 new CategoryObject(ActivityCategoryPlugin.OBJECT_TYPE, activity.getId(), 0L)));

    assertEquals("The category is added", Arrays.asList(5L), activityManager.getActivity(activity.getId()).getCategoryIds());
    assertMentions("A category keeps the mentions", activity.getId(), "hello @demo", demoIdentity);
  }

  public void testUnhiddenActivityKeepsMentions() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    activityManager.hideActivity(activity.getId());
    assertMentions("Hiding keeps the mentions", activity.getId(), "hello @demo", demoIdentity);

    // what the unhide endpoint does, ActivityRest#publishActivity
    ExoSocialActivity hiddenActivity = activityManager.getActivity(activity.getId());
    hiddenActivity.isHidden(false);
    activityManager.updateActivity(hiddenActivity, true);

    assertMentions("Showing it again keeps the mentions", activity.getId(), "hello @demo", demoIdentity);
  }

  public void testSharedCopyKeepsMentionsWhenOriginalIsUpdated() throws Exception {
    Space originalSpace = createSpace("MentionOriginalSpace", "john", "john", "demo");
    Space targetSpace = createSpace("MentionTargetSpace", "john", "john", "demo");
    ExoSocialActivity original = createMentioningActivity(identityManager.getOrCreateSpaceIdentity(originalSpace.getPrettyName()),
                                                          "original text");
    ExoSocialActivity shareTemplate = new ExoSocialActivityImpl();
    shareTemplate.setTitle("look @demo");
    shareTemplate.setType("sharedActivityTest");
    List<ExoSocialActivity> copies = activityManager.shareActivity(shareTemplate,
                                                                   original.getId(),
                                                                   Arrays.asList(targetSpace.getPrettyName()),
                                                                   new org.exoplatform.services.security.Identity("john"));
    assertEquals(1, copies.size());
    String copyId = copies.get(0).getId();
    assertMentions("The shared copy mentions demo", copyId, "look @demo", demoIdentity);

    ExoSocialActivity sharedOriginal = activityManager.getActivity(original.getId());
    assertEquals("The original knows its copy", 1, sharedOriginal.getShareActions().size());
    ActivitySharedActionsListener listener = new ActivitySharedActionsListener();
    FieldUtils.writeField(listener, "activityManager", activityManager, true);
    listener.updateActivity(new ActivityLifeCycleEvent(ActivityLifeCycleEvent.Type.UPDATE_ACTIVITY, sharedOriginal));

    assertMentions("An update of the original keeps the copy's mentions", copyId, "look @demo", demoIdentity);
  }

  public void testUpdatedCommentKeepsRoleMention() throws Exception {
    Space space = getSpaceInstance(0);
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    restartTransaction();
    ExoSocialActivity activity = createMentioningActivity(spaceIdentity, "hello");
    String title = "hi @member:" + spaceIdentity.getId();
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle(title);
    comment.setUserId(rootIdentity.getId());
    activityManager.saveComment(activity, comment);
    int members = space.getMembers().length;
    assertTrue(members > 0);
    assertEquals("The new comment mentions the members",
                 members,
                 activityManager.getActivity(comment.getId()).getMentionedIds().length);

    // the same text as it was typed: only the update differs
    ExoSocialActivity storedComment = activityManager.getActivity(comment.getId());
    storedComment.setTitle(title);
    activityManager.updateActivity(storedComment);

    assertEquals("The updated comment still mentions the members",
                 members,
                 activityManager.getActivity(comment.getId()).getMentionedIds().length);
  }

  public void testRemovedCategoryKeepsMentions() throws Exception {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    changeCategory(CategoryLinkService.EVENT_CATEGORY_LINK_ADDED, activity.getId());
    changeCategory(CategoryLinkService.EVENT_CATEGORY_LINK_REMOVED, activity.getId());

    assertTrue("The category is removed",
               CollectionUtils.isEmpty(activityManager.getActivity(activity.getId()).getCategoryIds()));
    assertMentions("A removed category keeps the mentions", activity.getId(), "hello @demo", demoIdentity);
  }

  /**
   * An edit removes the only mention the author took out of the text
   */
  public void testEditRemovesOnlyTheRemovedMention() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo and @mary");
    String displayedTitle = activity.getTitle();
    activity.setTitle(displayedTitle.substring(0, displayedTitle.indexOf(" and ")));
    activityManager.updateActivity(activity);

    assertMentions("The other mention is kept", activity.getId(), "hello @demo", demoIdentity);
  }

  public void testEditKeepsAPersonACommentMentions() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("see @demo");
    comment.setUserId(maryIdentity.getId());
    activityManager.saveComment(activity, comment);
    restartTransaction();

    ExoSocialActivity edited = activityManager.getActivity(activity.getId());
    edited.setTitle("hello");
    activityManager.updateActivity(edited);

    assertMentions("The comment still mentions demo", activity.getId(), "hello", demoIdentity);
  }

  /**
   * A link to someone the stored text doesn't name mentions nobody, and shows
   * the post to nobody more
   */
  public void testLinkToSomeoneNotMentionedStaysALink() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    String maryLink = createMentioningActivity(johnIdentity, "@mary").getTitle();
    int demoPosts = activityManager.getActivitiesWithListAccess(demoIdentity).getSize();
    int maryPosts = activityManager.getActivitiesWithListAccess(maryIdentity).getSize();
    assertTrue("The fixture is a link", maryLink.startsWith("<a "));

    activity.setTitle(activity.getTitle() + " " + maryLink);
    activityManager.updateActivity(activity);

    assertMentions("Only demo is mentioned", activity.getId(), "hello @demo " + maryLink, demoIdentity);
    assertEquals("Demo still sees it", demoPosts, activityManager.getActivitiesWithListAccess(demoIdentity).getSize());
    assertEquals("Mary sees nothing more", maryPosts, activityManager.getActivitiesWithListAccess(maryIdentity).getSize());
  }

  /**
   * A post in the stream of the people it mentions stays there, and enters no
   * other, when something else than its text changes
   */
  public void testRestoredMentionOpensThePostToNobodyMore() throws Exception {
    int maryPosts = activityManager.getActivitiesWithListAccess(maryIdentity).getSize();
    int demoPosts = activityManager.getActivitiesWithListAccess(demoIdentity).getSize();
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    assertEquals(demoPosts + 1, activityManager.getActivitiesWithListAccess(demoIdentity).getSize());

    changeCategory(CategoryLinkService.EVENT_CATEGORY_LINK_ADDED, activity.getId());
    restartTransaction();

    assertEquals(demoPosts + 1, activityManager.getActivitiesWithListAccess(demoIdentity).getSize());
    assertEquals(maryPosts, activityManager.getActivitiesWithListAccess(maryIdentity).getSize());
  }

  /**
   * Someone who joins the space after the post isn't added to the people it
   * mentions by a change of something else, so isn't notified
   */
  public void testNewMemberIsNotAddedToARoleMention() throws Exception {
    Space space = createSpace("MentionJoinedSpace", "john", "john", "demo");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    String title = "hello @member:" + spaceIdentity.getId();
    ExoSocialActivity activity = createMentioningActivity(spaceIdentity, title);
    assertMentions("The members are mentioned", activity.getId(), title, johnIdentity, demoIdentity);

    spaceService.addMember(spaceService.getSpaceById(space.getId()), "mary");
    restartTransaction();
    assertTrue(spaceService.isMember(spaceService.getSpaceById(space.getId()), "mary"));
    changeCategory(CategoryLinkService.EVENT_CATEGORY_LINK_ADDED, activity.getId());

    assertMentions("The new member isn't added", activity.getId(), title, johnIdentity, demoIdentity);
  }

  /**
   * Someone who joined the space after the post is mentioned once an edit names
   * them, whether the role stays in the text or not
   */
  public void testNewMemberNamedByAnEditIsMentioned() {
    Space space = createSpace("MentionNamedSpace", "john", "john", "demo");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    String title = "hello @member:" + spaceIdentity.getId();
    ExoSocialActivity activity = createMentioningActivity(spaceIdentity, title);
    ExoSocialActivity replaced = createMentioningActivity(spaceIdentity, title);
    spaceService.addMember(spaceService.getSpaceById(space.getId()), "mary");
    restartTransaction();

    activity.setTitle(title + " @mary");
    activityManager.updateActivity(activity);
    assertMentions("Mary is added", activity.getId(), title + " @mary", johnIdentity, demoIdentity, maryIdentity);

    replaced.setTitle("hello @mary");
    activityManager.updateActivity(replaced);
    assertMentions("Mary replaces the members", replaced.getId(), "hello @mary", maryIdentity);
  }

  /**
   * A person whose account was disabled since is removed with their name
   */
  public void testRemovedMentionOfADisabledUser() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo @mary");
    identityManager.processEnabledIdentity("demo", false);
    try {
      restartTransaction();
      ExoSocialActivity edited = activityManager.getActivity(activity.getId());
      edited.setTitle("hello @mary");
      activityManager.updateActivity(edited);

      assertMentions("Only mary stays", activity.getId(), "hello @mary", maryIdentity);
    } finally {
      identityManager.processEnabledIdentity("demo", true);
    }
  }

  /**
   * An action on the post keeps the mention of a person whose account was
   * disabled since, and the text as it was written
   */
  public void testAddedCategoryKeepsTheMentionOfADisabledUser() throws Exception {
    String title = "hello @demo and @mary me@acme.com";
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, title);
    identityManager.processEnabledIdentity("demo", false);
    try {
      restartTransaction();
      changeCategory(CategoryLinkService.EVENT_CATEGORY_LINK_ADDED, activity.getId());

      assertMentions("Both stay mentioned", activity.getId(), title, demoIdentity, maryIdentity);
    } finally {
      identityManager.processEnabledIdentity("demo", true);
    }
  }

  /**
   * A disabled person the text still names stays when someone else is removed
   */
  public void testRemovedMentionKeepsADisabledUserStillNamed() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo @mary");
    identityManager.processEnabledIdentity("demo", false);
    try {
      restartTransaction();
      ExoSocialActivity edited = activityManager.getActivity(activity.getId());
      edited.setTitle("hello @demo");
      activityManager.updateActivity(edited);

      assertMentions("Demo stays", activity.getId(), "hello @demo", demoIdentity);
    } finally {
      identityManager.processEnabledIdentity("demo", true);
    }
  }

  /**
   * Who a role still in the text named stays when someone else is removed, even
   * once the role names nobody anymore
   */
  public void testRemovedMentionKeepsARoleThatNamesNobodyNow() {
    Space space = createSpace("MentionEmptyRoleSpace", "john", "john", "demo", "mary");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    spaceService.addRedactor(spaceService.getSpaceById(space.getId()), "mary");
    restartTransaction();
    String title = "hello @redactor:" + spaceIdentity.getId();
    ExoSocialActivity activity = createMentioningActivity(spaceIdentity, title + " @demo");
    assertMentions("Both are mentioned", activity.getId(), title + " @demo", demoIdentity, maryIdentity);
    spaceService.removeRedactor(spaceService.getSpaceById(space.getId()), "mary");
    restartTransaction();

    ExoSocialActivity edited = activityManager.getActivity(activity.getId());
    edited.setTitle(title);
    activityManager.updateActivity(edited);

    assertMentions("Only demo is removed", activity.getId(), title, maryIdentity);
  }

  /**
   * An edited comment mentions the role it adds, and nobody once it is removed.
   * The comment is listed in nobody's activities.
   */
  public void testEditedCommentAddsAndRemovesARole() {
    Space space = createSpace("MentionCommentSpace", "john", "john", "demo");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    ExoSocialActivity activity = createMentioningActivity(spaceIdentity, "hello");
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("hi");
    comment.setUserId(johnIdentity.getId());
    activityManager.saveComment(activity, comment);
    restartTransaction();

    ExoSocialActivity edited = activityManager.getActivity(comment.getId());
    edited.setTitle("hi @member:" + spaceIdentity.getId());
    activityManager.updateActivity(edited);
    restartTransaction();
    assertEquals("The comment mentions the members",
                 Set.of(johnIdentity.getId(), demoIdentity.getId()),
                 Set.of(activityManager.getActivity(comment.getId()).getMentionedIds()));
    long commentId = Long.parseLong(comment.getId().replace("comment", ""));
    assertTrue("The comment is in no stream",
               CollectionUtils.isEmpty(getService(ActivityDAO.class).find(commentId).getStreamItems()));

    edited = activityManager.getActivity(comment.getId());
    edited.setTitle("hi");
    activityManager.updateActivity(edited);
    restartTransaction();
    assertEquals("The comment mentions nobody",
                 0,
                 activityManager.getActivity(comment.getId()).getMentionedIds().length);
    assertMentions("The post mentions nobody", activity.getId(), "hello");
  }

  /**
   * A person only a reply to a comment mentions stays mentioned by the post
   */
  public void testEditKeepsAPersonAReplyMentions() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("a comment");
    comment.setUserId(johnIdentity.getId());
    activityManager.saveComment(activity, comment);
    ExoSocialActivity reply = new ExoSocialActivityImpl();
    reply.setTitle("see @mary");
    reply.setUserId(johnIdentity.getId());
    reply.setParentCommentId(comment.getId());
    activityManager.saveComment(activity, reply);
    assertMentions("The reply mentions mary", activity.getId(), "hello @demo", demoIdentity, maryIdentity);

    ExoSocialActivity edited = activityManager.getActivity(activity.getId());
    edited.setTitle("hello");
    activityManager.updateActivity(edited);

    assertMentions("The reply still mentions mary", activity.getId(), "hello", maryIdentity);
  }

  /**
   * Removing a mention keeps the people a role still in the text named, one who
   * left the space since included
   */
  public void testRemovedMentionKeepsTheRoleOfTheText() {
    Space space = createSpace("MentionKeptRoleSpace", "john", "john", "demo");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    String title = "hello @member:" + spaceIdentity.getId();
    ExoSocialActivity activity = createMentioningActivity(spaceIdentity, title + " @mary");
    spaceService.removeMember(spaceService.getSpaceById(space.getId()), "demo");
    restartTransaction();

    ExoSocialActivity edited = activityManager.getActivity(activity.getId());
    edited.setTitle(title);
    activityManager.updateActivity(edited);

    assertMentions("Only mary is removed", activity.getId(), title, johnIdentity, demoIdentity);
  }

  /**
   * An edit that takes a role out of the text removes the people it named, one
   * who left the space since included
   */
  public void testRemovedRoleRemovesAFormerMember() {
    Space space = createSpace("MentionLeftSpace", "john", "john", "demo", "mary");
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    String title = "hello @member:" + spaceIdentity.getId();
    ExoSocialActivity activity = createMentioningActivity(spaceIdentity, title + " me@acme.com");
    assertMentions("Mary is mentioned", activity.getId(), title + " me@acme.com", johnIdentity, demoIdentity, maryIdentity);
    spaceService.removeMember(spaceService.getSpaceById(space.getId()), "mary");
    restartTransaction();

    ExoSocialActivity edited = activityManager.getActivity(activity.getId());
    edited.setTitle("hello me@acme.com");
    activityManager.updateActivity(edited);

    assertMentions("Nobody is mentioned", activity.getId(), "hello me@acme.com");
  }

  /**
   * A post whose mentions were lost, its text still naming them, isn't
   * repaired: that would notify them again
   */
  public void testLostMentionsAreNotAddedAgain() throws Exception {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    ActivityDAO activityDAO = getService(ActivityDAO.class);
    ActivityEntity entity = activityDAO.find(Long.parseLong(activity.getId()));
    entity.setMentionerIds(new HashSet<>());
    activityDAO.update(entity);
    restartTransaction();
    getService(SocialStorageCacheService.class).getActivityCache().clearCache();

    changeCategory(CategoryLinkService.EVENT_CATEGORY_LINK_ADDED, activity.getId());

    assertMentions("Nobody is added", activity.getId(), "hello @demo");
  }

  /**
   * The previous mentions given to the notifications are the current ones, and
   * the listeners are told the content didn't change
   */
  public void testUnchangedTextNotifiesNobodyAgain() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    List<Boolean> contentChanges = new ArrayList<>();
    AtomicBoolean capturing = new AtomicBoolean(true);
    activityManager.addActivityEventListener(new ActivityListenerPlugin() {
      @Override
      public void updateActivity(ActivityLifeCycleEvent event) {
        if (capturing.get()) {
          contentChanges.add(event.isContentChanged());
        }
      }
    });
    try {
      activityManager.updateActivity(activity);
    } finally {
      capturing.set(false);
    }

    assertEquals("The content didn't change", Arrays.asList(false), contentChanges);
    assertEquals("The people to notify are the added ones, none here",
                 demoIdentity.getId(),
                 activity.getTemplateParams().get("PreviousMentions"));
    assertMentions("The mentions are kept", activity.getId(), "hello @demo", demoIdentity);
  }

  /**
   * The body read with its links is stored with its mentions
   */
  public void testUpdatedBodyKeepsItsMentions() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("hello");
    activity.setBody("look @demo");
    activity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    ExoSocialActivity loaded = activityManager.getActivity(activity.getId());
    assertTrue("The body is read with a link", loaded.getBody().contains("<a "));
    activityManager.updateActivity(loaded);
    restartTransaction();

    assertEquals("look @demo", getService(ActivityDAO.class).find(Long.parseLong(activity.getId())).getBody());
  }

  /**
   * An update that gives some template params only keeps the mentions of the
   * others, and a listed param read with its links keeps its own
   */
  public void testTemplateParamsKeepMentions() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("a link");
    activity.setUserId(johnIdentity.getId());
    Map<String, String> templateParams = new HashMap<>();
    templateParams.put(BaseActivityProcessorPlugin.TEMPLATE_PARAM_TO_PROCESS, "message");
    templateParams.put("message", "look @demo");
    activity.setTemplateParams(templateParams);
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    ExoSocialActivity partial = activityManager.getActivity(activity.getId());
    partial.setTemplateParams(new HashMap<>(Map.of("other", "value")));
    activityManager.updateActivity(partial);
    assertMentions("The params not given keep their mentions", activity.getId(), "a link", demoIdentity);

    ExoSocialActivity loaded = activityManager.getActivity(activity.getId());
    assertTrue("The param is read with a link", loaded.getTemplateParams().get("message").contains("<a "));
    activityManager.updateActivity(loaded);
    assertMentions("The params given back keep their mentions", activity.getId(), "a link", demoIdentity);
    assertEquals("look @demo",
                 getService(ActivityDAO.class).find(Long.parseLong(activity.getId())).getTemplateParams().get("message"));
  }

  /**
   * A comment that mentions a role, read with its link: a like and an update
   * keep the members
   */
  public void testLikedAndUpdatedCommentKeepsRoleMention() throws Exception {
    // the container holds no plugin for the spaces: without it, a role isn't read
    // as a link
    SpacePermanentLinkPlugin spaceLinkPlugin = new SpacePermanentLinkPlugin();
    FieldUtils.writeField(spaceLinkPlugin, "spaceService", spaceService, true);
    PermanentLinkService permanentLinkService = getService(PermanentLinkService.class);
    permanentLinkService.addPlugin(spaceLinkPlugin);
    try {
      Space space = getSpaceInstance(0);
      Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
      restartTransaction();
      ExoSocialActivity activity = createMentioningActivity(spaceIdentity, "hello");
      String title = "hi @member:" + spaceIdentity.getId();
      ExoSocialActivity comment = new ExoSocialActivityImpl();
      comment.setTitle(title);
      comment.setUserId(rootIdentity.getId());
      activityManager.saveComment(activity, comment);
      List<String> members = Arrays.stream(activityManager.getActivity(comment.getId()).getMentionedIds()).sorted().toList();
      assertFalse(members.isEmpty());

      activityManager.saveLike(activityManager.getActivity(comment.getId()), maryIdentity);
      restartTransaction();
      assertEquals("A like keeps the members",
                   members,
                   Arrays.stream(activityManager.getActivity(comment.getId()).getMentionedIds()).sorted().toList());

      ExoSocialActivity loaded = activityManager.getActivity(comment.getId());
      assertTrue("The role is read as a link", loaded.getTitle().contains("group-role-mention"));
      activityManager.updateActivity(loaded);
      restartTransaction();
      assertEquals("An update keeps the members",
                   members,
                   Arrays.stream(activityManager.getActivity(comment.getId()).getMentionedIds()).sorted().toList());
      assertEquals(title, getService(ActivityDAO.class).find(Long.parseLong(comment.getId().replace("comment", ""))).getTitle());
    } finally {
      ((Map<?, ?>) FieldUtils.readField(permanentLinkService, "plugins", true)).remove(SpacePermanentLinkPlugin.OBJECT_TYPE);
    }
  }

  /**
   * EVA's edit of a post turns the links back into mentions before it saves
   * the text (EXO-98286): the mentions are the same
   */
  public void testTextSavedWithItsMentionsKeepsThem() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "<p>hello @demo</p>");
    assertTrue("The post is read with a link", activity.getTitle().contains("<a "));
    activity.setTitle("<p>hello @demo</p>");
    activityManager.updateActivity(activity);

    assertMentions("The mentions are kept", activity.getId(), "<p>hello @demo</p>", demoIdentity);
  }

  /**
   * A post and its comment mention the same role: deleting the comment keeps
   * the members the post mentions
   */
  public void testDeletedCommentKeepsThePostRoleMention() {
    Space space = getSpaceInstance(0);
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    restartTransaction();
    String title = "hello @member:" + spaceIdentity.getId();
    ExoSocialActivity activity = createMentioningActivity(spaceIdentity, title);
    List<String> members = Arrays.stream(activity.getMentionedIds()).sorted().toList();
    assertFalse(members.isEmpty());
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("hi @member:" + spaceIdentity.getId());
    comment.setUserId(rootIdentity.getId());
    activityManager.saveComment(activity, comment);
    restartTransaction();

    activityManager.deleteComment(activity.getId(), comment.getId());
    restartTransaction();

    assertEquals("The post still mentions the members",
                 members,
                 Arrays.stream(activityManager.getActivity(activity.getId()).getMentionedIds()).sorted().toList());
  }

  /**
   * A person a reply under another comment mentions too stays mentioned; a
   * person only the deleted comment and its own reply mention doesn't
   */
  public void testDeletedCommentCountsTheRepliesLeft() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello");
    ExoSocialActivity kept = saveComment(activity, null, "a comment");
    saveComment(activity, kept.getId(), "see @mary");
    ExoSocialActivity deleted = saveComment(activity, null, "hi @mary @demo");
    saveComment(activity, deleted.getId(), "yes @demo");
    assertMentions("Both are mentioned", activity.getId(), "hello", demoIdentity, maryIdentity);

    activityManager.deleteComment(activity.getId(), deleted.getId());

    assertMentions("The reply left still mentions mary", activity.getId(), "hello", maryIdentity);
  }

  /**
   * A person only the deleted comment mentions goes, their account disabled
   * since or not
   */
  public void testDeletedCommentRemovesADisabledUser() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello");
    ExoSocialActivity comment = saveComment(activity, null, "hi @demo");
    assertMentions("Demo is mentioned", activity.getId(), "hello", demoIdentity);
    identityManager.processEnabledIdentity("demo", false);
    try {
      restartTransaction();
      activityManager.deleteComment(activity.getId(), comment.getId());

      assertMentions("Nobody is mentioned", activity.getId(), "hello");
    } finally {
      identityManager.processEnabledIdentity("demo", true);
    }
  }

  /**
   * The usernames of a post are its own, those of a comment too, without the
   * roles, while the people a post mentions count those of its comments
   */
  public void testMentionedUsernamesLeaveOutTheOnesOfTheComments() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo and @member:12");
    ExoSocialActivity comment = saveComment(activity, null, "see @mary");
    assertMentions("The post counts its comment", activity.getId(), "hello @demo and @member:12", demoIdentity, maryIdentity);

    assertEquals(Set.of("demo"), activityManager.getMentionedUsernames(activity.getId()));
    assertEquals(Set.of("mary"), activityManager.getMentionedUsernames(comment.getId()));
    assertEquals("A comment is found by its number alone too",
                 Set.of("mary"),
                 activityManager.getMentionedUsernames(comment.getId().replace("comment", "")));
  }

  /**
   * The text tells the mentions of a post whose mentioned people were lost
   */
  public void testMentionedUsernamesOfAPostWhoseMentionsWereLost() {
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo");
    ActivityDAO activityDAO = getService(ActivityDAO.class);
    ActivityEntity entity = activityDAO.find(Long.parseLong(activity.getId()));
    entity.setMentionerIds(new HashSet<>());
    activityDAO.update(entity);
    restartTransaction();
    getService(SocialStorageCacheService.class).getActivityCache().clearCache();
    assertMentions("The mentions are lost", activity.getId(), "hello @demo");

    assertEquals(Set.of("demo"), activityManager.getMentionedUsernames(activity.getId()));
  }

  /**
   * A link to a profile isn't a mention, though it's read as one; an edit is
   * seen at once
   */
  public void testMentionedUsernamesLeaveOutTheLinks() {
    String maryLink = createMentioningActivity(johnIdentity, "@mary").getTitle();
    assertTrue("The fixture is a link", maryLink.startsWith("<a "));
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello " + maryLink);
    assertEquals(Set.of(), activityManager.getMentionedUsernames(activity.getId()));

    activity.setTitle("hello @demo");
    activityManager.updateActivity(activity);

    assertEquals(Set.of("demo"), activityManager.getMentionedUsernames(activity.getId()));
  }

  /**
   * The template params that can hold mentions count, the others don't
   */
  public void testMentionedUsernamesOfTheTemplateParams() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("a link");
    activity.setUserId(johnIdentity.getId());
    activity.setTemplateParams(new HashMap<>(Map.of(BaseActivityProcessorPlugin.TEMPLATE_PARAM_TO_PROCESS,
                                                    "message",
                                                    "message",
                                                    "look @demo",
                                                    "other",
                                                    "look @mary")));
    activityManager.saveActivityNoReturn(johnIdentity, activity);

    assertEquals(Set.of("demo"), activityManager.getMentionedUsernames(activity.getId()));
  }

  /**
   * A name that is nobody's, or a disabled user's, mentions nobody
   */
  public void testMentionedUsernamesLeaveOutTheNamesOfNobody() throws IllegalAccessException {
    // MentionUtils keeps the first container's manager, and the suite boots several
    FieldUtils.writeStaticField(MentionUtils.class, "identityManager", identityManager, true);
    ExoSocialActivity activity = createMentioningActivity(johnIdentity, "hello @demo @mary @nobodyhere");
    identityManager.processEnabledIdentity("mary", false);
    try {
      restartTransaction();
      assertEquals(Set.of("demo"), activityManager.getMentionedUsernames(activity.getId()));
    } finally {
      identityManager.processEnabledIdentity("mary", true);
    }
  }

  public void testMentionedUsernamesOfNoActivity() {
    assertEquals(Set.of(), activityManager.getMentionedUsernames(null));
    assertEquals(Set.of(), activityManager.getMentionedUsernames(""));
    assertEquals(Set.of(), activityManager.getMentionedUsernames("999999999"));
  }

  private ExoSocialActivity saveComment(ExoSocialActivity activity, String parentCommentId, String title) {
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle(title);
    comment.setUserId(johnIdentity.getId());
    comment.setParentCommentId(parentCommentId);
    activityManager.saveComment(activity, comment);
    return comment;
  }

  private void changeCategory(String eventName, String activityId) throws Exception {
    CategoryLinkModifiedListener listener = new CategoryLinkModifiedListener();
    FieldUtils.writeField(listener, "activityManager", activityManager, true);
    listener.onEvent(new Event<>(eventName, 5L, new CategoryObject(ActivityCategoryPlugin.OBJECT_TYPE, activityId, 0L)));
  }

  private ExoSocialActivity createMentioningActivity(Identity streamOwner, String title) {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(title);
    activity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(streamOwner, activity);
    return activityManager.getActivity(activity.getId());
  }

  private void assertMentions(String message, String activityId, String storedTitle, Identity... mentioned) {
    restartTransaction();
    List<String> expected = Arrays.stream(mentioned).map(Identity::getId).sorted().toList();
    List<String> actual = Arrays.stream(activityManager.getActivity(activityId).getMentionedIds()).sorted().toList();
    String actualTitle = getService(ActivityDAO.class).find(Long.parseLong(activityId)).getTitle();
    assertEquals(message + " (mentioned people | stored text)", expected + " | " + storedTitle, actual + " | " + actualTitle);
  }

  public void testLikeCommentActivity() throws Exception {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("hello");
    activity.setUserId(rootIdentity.getId());
    activityManager.saveActivityNoReturn(rootIdentity, activity);

    // demo comment on root's activity
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("demo comment");
    comment.setUserId(demoIdentity.getId());
    activityManager.saveComment(activity, comment);

    // check feed of demo
    RealtimeListAccess<ExoSocialActivity> demoActivities = activityManager.getActivityFeedWithListAccess(demoIdentity);
    assertEquals(1, demoActivities.getSize());
    assertEquals(1, demoActivities.load(0, 10).length);

    // check my activities of demo
    demoActivities = activityManager.getActivitiesWithListAccess(demoIdentity);
    assertEquals(1, demoActivities.getSize());
    assertEquals(1, demoActivities.load(0, 10).length);

    // john like root activity
    activityManager.saveLike(comment, johnIdentity);

    RealtimeListAccess<ExoSocialActivity> johnActivities = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals(1, johnActivities.getSize());
    assertEquals(1, johnActivities.load(0, 10).length);

    // check my activities of demo
    johnActivities = activityManager.getActivitiesWithListAccess(johnIdentity);
    assertEquals(1, johnActivities.getSize());
    assertEquals(1, johnActivities.load(0, 10).length);
  }

  public void testLikeSubCommentActivity() throws Exception {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("hello");
    activity.setUserId(rootIdentity.getId());
    activityManager.saveActivityNoReturn(rootIdentity, activity);

    // demo comment on root's activity
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("demo comment");
    comment.setUserId(demoIdentity.getId());
    activityManager.saveComment(activity, comment);

    // mary reply on demo's comment
    ExoSocialActivity commentReply = new ExoSocialActivityImpl();
    commentReply.setTitle("mary comment reply");
    commentReply.setUserId(maryIdentity.getId());
    commentReply.setParentCommentId(comment.getId());
    activityManager.saveComment(activity, commentReply);

    // check feed of demo
    RealtimeListAccess<ExoSocialActivity> demoActivities = activityManager.getActivityFeedWithListAccess(demoIdentity);
    assertEquals(1, demoActivities.getSize());
    assertEquals(1, demoActivities.load(0, 10).length);

    // check feed of mary
    RealtimeListAccess<ExoSocialActivity> maryActivities = activityManager.getActivityFeedWithListAccess(maryIdentity);
    assertEquals(1, maryActivities.getSize());
    assertEquals(1, maryActivities.load(0, 10).length);

    // check my activities of demo
    demoActivities = activityManager.getActivitiesWithListAccess(demoIdentity);
    assertEquals(1, demoActivities.getSize());
    assertEquals(1, demoActivities.load(0, 10).length);

    // check my activities of mary
    maryActivities = activityManager.getActivitiesWithListAccess(maryIdentity);
    assertEquals(1, maryActivities.getSize());
    assertEquals(1, maryActivities.load(0, 10).length);

    RealtimeListAccess<ExoSocialActivity> johnActivities = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals(0, johnActivities.getSize());
    assertEquals(0, johnActivities.load(0, 10).length);

    // john like mary comment
    activityManager.saveLike(commentReply, johnIdentity);

    johnActivities = activityManager.getActivityFeedWithListAccess(johnIdentity);
    assertEquals(1, johnActivities.getSize());
    assertEquals(1, johnActivities.load(0, 10).length);
  }

  @SneakyThrows
  public void testGetActivityCategoryIds() {
    String userId = rootIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("activityTitle");
    activity.setUserId(userId);
    activity.setCategoryIds(List.of(2L));
    activityManager.saveActivityNoReturn(rootIdentity, activity);

    assertEquals(List.of(2L), activityManager.getActivityCategoryIds(0L, "root"));
  }

  private void createActivityToOtherIdentity(Identity posterIdentity,
                                             Identity targetIdentity,
                                             int number) {

    for (int i = 0; i < number; i++) {
      ExoSocialActivity activity = new ExoSocialActivityImpl();

      activity.setTitle("title " + i);
      activity.setUserId(posterIdentity.getId());
      try {
        activityManager.saveActivityNoReturn(targetIdentity, activity);
      } catch (Exception e) {
        LOG.error("can not save activity.", e);
      }
    }
  }

  /**
   * Gets an instance of the space.
   * 
   * @param spaceService
   * @param number
   * @return
   * @throws Exception
   * @since 1.2.0-GA
   */
  private Space getSpaceInstance(int number) {
    Space space = new Space();
    space.setDisplayName("my space " + number);
    space.setPrettyName(space.getDisplayName());
    space.setRegistration(Space.OPEN);
    space.setDescription("add new space " + number);
    space.setVisibility(Space.PUBLIC);
    space.setRegistration(Space.VALIDATION);
    space.setGroupId(SpaceUtils.SPACE_GROUP + "/" + space.getPrettyName());
    space.setUrl(space.getPrettyName());
    String[] managers = new String[] { "demo", "john" };
    String[] members = new String[] { "raul", "ghost", "demo", "john" };
    String[] publishers = new String[] { "demo" };
    String[] redactors = new String[] { "john" };
    String[] invitedUsers = new String[] { "mary", "paul" };
    String[] pendingUsers = new String[] { "jame" };
    space.setInvitedUsers(invitedUsers);
    space.setPendingUsers(pendingUsers);
    space.setManagers(managers);
    space.setMembers(members);
    space.setRedactors(redactors);
    space.setPublishers(publishers);
    spaceStorage.saveSpace(space, true);
    return space;
  }

  private void addActivityTypePlugin(ActivityManager activityManager, String activityType, boolean enabled) {
    InitParams params = new InitParams();
    ValueParam param = new ValueParam();
    param.setName(ActivityTypePlugin.ACTIVITY_TYPE_PARAM);
    param.setValue(activityType);
    params.addParameter(param);
    param = new ValueParam();
    param.setName(ActivityTypePlugin.ENABLE_NOTIFICATION_PARAM);
    param.setValue(String.valueOf(enabled));
    params.addParameter(param);
    activityManager.addActivityTypePlugin(new ActivityTypePlugin(params) {
      @Override
      public boolean isEnableNotification(ExoSocialActivity activity, String username) {
        return !StringUtils.equals(username, "root3") && super.isEnableNotification();
      }
    });
  }

  /**
   * Populates activity.
   * 
   * @param user
   * @param number
   */
  private void populateActivityMass(Identity user, int number) {
    for (int i = 0; i < number; i++) {
      ExoSocialActivity activity = new ExoSocialActivityImpl();
      activity.setTitle("title " + i);
      activity.setUserId(user.getId());
      try {
        activityManager.saveActivityNoReturn(user, activity);
      } catch (Exception e) {
        LOG.error("can not save activity.", e);
      }
    }
  }

  /**
   * Creates activity.
   * 
   * @return ExoSocialActivity
   */
  private ExoSocialActivity createActivity() {
    String activityTitle = "activity title";
    String userId = rootIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(activity);
    return activityManager.getActivity(activity.getId());
  }

  /**
   * Creates comment.
   * 
   * @param activity
   * @param type
   * @param titleId
   * @return ExoSocialActivity
   */
  private ExoSocialActivity createComment(ExoSocialActivity activity, String type, String titleId) {
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setUserId(rootIdentity.getId());
    comment.setTemplateParams(new HashMap<String, String>());
    comment.setTitle("comment title");
    comment.setType(type);
    comment.setTitleId(titleId);
    activityManager.saveComment(activity, comment);
    return activityManager.getActivity(comment.getId());
  }

  private Space createSpace(String spaceName, String creator, String... members) {
    Space space = new Space();
    space.setDisplayName(spaceName);
    space.setPrettyName(spaceName);
    space.setGroupId("/spaces/" + space.getPrettyName());
    space.setRegistration(Space.OPEN);
    space.setDescription("description of space" + spaceName);
    space.setVisibility(Space.PRIVATE);
    space.setRegistration(Space.OPEN);
    String[] managers = new String[] { creator };
    space.setManagers(managers);
    Space createdSpace = spaceService.createSpace(space);
    if (ArrayUtils.isNotEmpty(members)) {
      Arrays.stream(members).forEach(u -> spaceService.addMember(createdSpace, u));
    }
    if (ArrayUtils.isNotEmpty(createdSpace.getRedactors())) {
      Arrays.stream(createdSpace.getRedactors()).forEach(u -> spaceService.removeRedactor(createdSpace, u));
    }
    return createdSpace;
  }

  protected Identity createIdentity(String username) {
    Identity identity = identityManager.getOrCreateUserIdentity(username);
    Profile profile = new Profile(identity);
    profile.setProperty(Profile.FIRST_NAME, username);
    profile.setProperty(Profile.LAST_NAME, username);
    identity.setProfile(profile);
    identityManager.updateProfile(profile);
    if (identity.isDeleted() || !identity.isEnable()) {
      identity.setDeleted(false);
      identity.setEnable(true);
      identityManager.updateIdentity(identity);
    }
    return identityManager.getOrCreateUserIdentity(username);
  }

  private void deleteSpaceAutomaticActivities(Space space) {
    Identity spaceIdentity = identityManager.getOrCreateSpaceIdentity(space.getPrettyName());
    RealtimeListAccess<ExoSocialActivity> spaceActivitiesListAccess = activityManager.getActivitiesOfSpaceWithListAccess(spaceIdentity);
    if (spaceActivitiesListAccess.getSize() > 0) {
      // Ensure that automatic Space Activity is removed
      assertEquals(1, spaceActivitiesListAccess.getSize());
      activityManager.deleteActivity(spaceActivitiesListAccess.loadIdsAsList(0, 1).get(0));
      restartTransaction();
    }
  }

  @SneakyThrows
  private void deleteRelationshipAutomaticActivities(Identity identity) {
    ActivityFilter userActivityFilter = new ActivityFilter();
    userActivityFilter.setStreamType(ActivityStreamType.ALL_STREAM);
    RealtimeListAccess<ExoSocialActivity> userActivities = activityManager.getActivitiesByFilterWithListAccess(identity, userActivityFilter);
    if (userActivities.getSize() > 1) {
      // Ensure that automatic Relationship Activity is removed
      List<ExoSocialActivity> activityList = userActivities.loadAsList(0, 100);
      activityList.stream()
                  .filter(a -> StringUtils.equals(a.getType(), RelationshipPublisher.USER_ACTIVITIES_FOR_RELATIONSHIP))
                  .forEach(activityManager::deleteActivity);
      restartTransaction();
    }
  }

  /**
   * An activity list or count read through {@link CachedActivityStorage} is
   * loaded from the storage and leaves nothing in the activity list and count
   * caches: an entry keyed by a new ActivityListKey is never read back.
   */
  @SneakyThrows
  public void testActivityListsAndCountsLeaveNothingInTheListCaches() {
    SocialStorageCacheService cacheService = getContainer().getComponentInstanceOfType(SocialStorageCacheService.class);
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("uncached list activity");
    activity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    ((CachedActivityStorage) activityStorage).clearCache();

    List<ExoSocialActivity> activities = activityStorage.getUserActivities(johnIdentity, 0, 10);
    int count = activityStorage.getNumberOfUserActivities(johnIdentity);

    assertTrue(activities.stream().anyMatch(a -> activity.getId().equals(a.getId())));
    assertTrue(count >= 1);
    assertEquals(0, cacheService.getActivitiesCache().getCacheSize());
    assertEquals(0, cacheService.getActivitiesCountCache().getCacheSize());
  }

}
