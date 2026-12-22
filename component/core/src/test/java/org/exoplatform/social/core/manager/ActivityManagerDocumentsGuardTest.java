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
package org.exoplatform.social.core.manager;

import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.mockito.ArgumentCaptor;

import org.exoplatform.social.core.activity.model.ActivityFile;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.test.AbstractCoreTest;

import io.meeds.social.space.security.exception.ActivityAttachmentRefusedException;
import io.meeds.social.space.security.service.SpaceSecurityService;

/**
 * An activity or a comment carrying a document of a space keeping its
 * documents inside into another stream is refused before anything is stored
 * (eXip 7.3.0.51, D-19). The decision is the plugins'; these tests pin when the
 * activity manager asks it, with which stream and stored version, and that a
 * refusal stores nothing.
 */
public class ActivityManagerDocumentsGuardTest extends AbstractCoreTest {

  private static final String  DOCUMENT_PARAM = "DOCPATH";

  private ActivityManagerImpl  activityManager;

  private SpaceSecurityService spaceSecurityService;

  private Identity             johnIdentity;

  private Identity             spaceIdentity;

  @Override
  public void setUp() throws Exception {
    super.setUp();
    activityManager = (ActivityManagerImpl) getService(ActivityManager.class);
    spaceSecurityService = mock(SpaceSecurityService.class);
    activityManager.setSpaceSecurityService(spaceSecurityService);
    johnIdentity = identityManager.getOrCreateUserIdentity("john");
    spaceIdentity = identityManager.getOrCreateSpaceIdentity(createSpace("guardstream").getPrettyName());
  }

  @Override
  public void tearDown() throws Exception {
    activityManager.setSpaceSecurityService(null);
    super.tearDown();
  }

  public void testAPostCarryingADocumentIsDecidedForItsStream() {
    ExoSocialActivity activity = newActivity(Map.of(DOCUMENT_PARAM, "/Groups/spaces/other/Documents/a.docx"));

    activityManager.saveActivityNoReturn(spaceIdentity, activity);

    verify(spaceSecurityService).checkActivityDocuments(same(spaceIdentity), same(activity), isNull());
    assertNotNull(activityManager.getActivity(activity.getId()));
  }

  public void testAPostCarryingAFileIsDecided() {
    ExoSocialActivity activity = newActivity(null);
    ActivityFile file = new ActivityFile();
    file.setId("documentId");
    activity.setFiles(List.of(file));
    doThrow(refusal()).when(spaceSecurityService).checkActivityDocuments(any(), any(), any());

    assertThrows(ActivityAttachmentRefusedException.class, () -> activityManager.saveActivityNoReturn(spaceIdentity, activity));
  }

  public void testARefusedPostIsNotStored() throws Exception {
    ExoSocialActivity activity = newActivity(Map.of(DOCUMENT_PARAM, "/Groups/spaces/other/Documents/a.docx"));
    doThrow(refusal()).when(spaceSecurityService).checkActivityDocuments(any(), any(), any());

    assertThrows(ActivityAttachmentRefusedException.class, () -> activityManager.saveActivityNoReturn(spaceIdentity, activity));

    assertNull(activity.getId());
    assertEquals(0, activityManager.getActivitiesOfSpaceWithListAccess(spaceIdentity).getSize());
  }

  /**
   * A post naming no file and no template parameter carries no document: the
   * plugins are not asked and its stream is not resolved
   */
  public void testAPostWithNeitherFileNorParameterAsksNothing() {
    ExoSocialActivity activity = newActivity(null);

    activityManager.saveActivityNoReturn(spaceIdentity, activity);

    verify(spaceSecurityService, never()).checkActivityDocuments(any(), any(), any());
    assertNotNull(activityManager.getActivity(activity.getId()));
  }

  public void testACommentIsDecidedForItsActivityStream() {
    ExoSocialActivity activity = newActivity(null);
    activityManager.saveActivityNoReturn(spaceIdentity, activity);
    ExoSocialActivity comment = newActivity(Map.of(DOCUMENT_PARAM, "/Groups/spaces/other/Documents/a.docx"));

    activityManager.saveComment(activity, comment);

    ArgumentCaptor<Identity> streamOwner = ArgumentCaptor.forClass(Identity.class);
    verify(spaceSecurityService).checkActivityDocuments(streamOwner.capture(), same(comment), isNull());
    assertEquals(spaceIdentity.getId(), streamOwner.getValue().getId());
  }

  public void testARefusedCommentIsNotStored() throws Exception {
    ExoSocialActivity activity = newActivity(null);
    activityManager.saveActivityNoReturn(spaceIdentity, activity);
    ExoSocialActivity comment = newActivity(Map.of(DOCUMENT_PARAM, "/Groups/spaces/other/Documents/a.docx"));
    doThrow(refusal()).when(spaceSecurityService).checkActivityDocuments(any(), same(comment), any());

    assertThrows(ActivityAttachmentRefusedException.class, () -> activityManager.saveComment(activity, comment));

    assertEquals(0, activityManager.getCommentsWithListAccess(activity).getSize());
  }

  public void testACommentUpdateIsDecidedAgainstItsStoredVersion() {
    ExoSocialActivity activity = newActivity(null);
    activityManager.saveActivityNoReturn(spaceIdentity, activity);
    ExoSocialActivity comment = newActivity(null);
    activityManager.saveComment(activity, comment);
    ExoSocialActivity update = newActivity(Map.of(DOCUMENT_PARAM, "/Groups/spaces/other/Documents/a.docx"));
    update.setId(comment.getId());

    activityManager.saveComment(activity, update);

    ArgumentCaptor<Identity> streamOwner = ArgumentCaptor.forClass(Identity.class);
    ArgumentCaptor<ExoSocialActivity> stored = ArgumentCaptor.forClass(ExoSocialActivity.class);
    verify(spaceSecurityService).checkActivityDocuments(streamOwner.capture(), same(update), stored.capture());
    assertEquals(spaceIdentity.getId(), streamOwner.getValue().getId());
    assertNotSame(update, stored.getValue());
    assertEquals(comment.getId(), stored.getValue().getId());
    assertNull(stored.getValue().getTemplateParams().get(DOCUMENT_PARAM));
  }

  /**
   * A comment edited through updateActivity, as the REST comment edit does, is
   * decided for its activity's stream against the stored comment. Mutants: the
   * comment's stored version left out or replaced by the edited comment, the
   * update not asked.
   */
  public void testACommentEditedThroughUpdateActivityIsDecidedForItsActivityStream() {
    ExoSocialActivity activity = newActivity(null);
    activityManager.saveActivityNoReturn(spaceIdentity, activity);
    ExoSocialActivity comment = newActivity(null);
    activityManager.saveComment(activity, comment);
    ExoSocialActivity update = activityManager.getActivity(comment.getId());
    update.setTemplateParams(new HashMap<>(Map.of(DOCUMENT_PARAM, "/Groups/spaces/other/Documents/a.docx")));

    activityManager.updateActivity(update, true);

    ArgumentCaptor<Identity> streamOwner = ArgumentCaptor.forClass(Identity.class);
    ArgumentCaptor<ExoSocialActivity> stored = ArgumentCaptor.forClass(ExoSocialActivity.class);
    verify(spaceSecurityService).checkActivityDocuments(streamOwner.capture(), same(update), stored.capture());
    assertEquals(spaceIdentity.getId(), streamOwner.getValue().getId());
    assertNotSame(update, stored.getValue());
    assertEquals(comment.getId(), stored.getValue().getId());
    assertNull(stored.getValue().getTemplateParams().get(DOCUMENT_PARAM));
  }

  public void testAnUpdateIsDecidedForItsStreamAgainstItsStoredVersion() {
    ExoSocialActivity activity = newActivity(null);
    activityManager.saveActivityNoReturn(spaceIdentity, activity);
    ExoSocialActivity update = activityManager.getActivity(activity.getId());
    update.setTemplateParams(new HashMap<>(Map.of(DOCUMENT_PARAM, "/Groups/spaces/other/Documents/a.docx")));

    activityManager.updateActivity(update, true);

    ArgumentCaptor<Identity> streamOwner = ArgumentCaptor.forClass(Identity.class);
    ArgumentCaptor<ExoSocialActivity> stored = ArgumentCaptor.forClass(ExoSocialActivity.class);
    verify(spaceSecurityService).checkActivityDocuments(streamOwner.capture(), same(update), stored.capture());
    assertEquals(spaceIdentity.getId(), streamOwner.getValue().getId());
    assertEquals(activity.getId(), stored.getValue().getId());
    assertNull(stored.getValue().getTemplateParams().get(DOCUMENT_PARAM));
  }

  public void testARefusedUpdateIsNotStored() {
    ExoSocialActivity activity = newActivity(null);
    activityManager.saveActivityNoReturn(spaceIdentity, activity);
    ExoSocialActivity update = activityManager.getActivity(activity.getId());
    update.setTitle("changed");
    update.setTemplateParams(new HashMap<>(Map.of(DOCUMENT_PARAM, "/Groups/spaces/other/Documents/a.docx")));
    doThrow(refusal()).when(spaceSecurityService).checkActivityDocuments(any(), same(update), any());

    assertThrows(ActivityAttachmentRefusedException.class, () -> activityManager.updateActivity(update, true));

    ExoSocialActivity stored = activityManager.getActivity(activity.getId());
    assertEquals("activity", stored.getTitle());
    assertNull(stored.getTemplateParams().get(DOCUMENT_PARAM));
  }

  /**
   * Each copy of a share is decided for its target stream against the activity
   * shared, so that the documents it already carries are not decided again
   * (row #10: the share proceeds, the access is the documents' spaces'
   * decision); a document only the share's template names is decided as a
   * post's (row #11). Mutant: a copy decided against no stored version.
   */
  public void testEachCopyOfAShareIsDecidedAgainstTheActivityShared() throws Exception {
    ExoSocialActivity original = newActivity(null);
    activityManager.saveActivityNoReturn(spaceIdentity, original);
    Space target = createSpace("guardtarget");
    ExoSocialActivity template = newActivity(Map.of(DOCUMENT_PARAM, "/Groups/spaces/guardstream/Documents/a.docx"));

    List<ExoSocialActivity> shared = activityManager.shareActivity(template,
                                                                   original.getId(),
                                                                   List.of(target.getPrettyName()),
                                                                   new org.exoplatform.services.security.Identity("john"));

    ArgumentCaptor<Identity> streamOwner = ArgumentCaptor.forClass(Identity.class);
    ArgumentCaptor<ExoSocialActivity> stored = ArgumentCaptor.forClass(ExoSocialActivity.class);
    verify(spaceSecurityService).checkActivityDocuments(streamOwner.capture(), same(shared.get(0)), stored.capture());
    assertEquals(target.getPrettyName(), streamOwner.getValue().getRemoteId());
    assertEquals(original.getId(), stored.getValue().getId());
  }

  /**
   * Every copy of a share is decided before the first is stored: a copy
   * refused for one target stores none in the other. Mutant: each copy decided
   * and stored in turn.
   */
  public void testARefusedShareStoresNoCopy() throws Exception {
    ExoSocialActivity original = newActivity(null);
    activityManager.saveActivityNoReturn(spaceIdentity, original);
    Space firstTarget = createSpace("guardfirst");
    Space secondTarget = createSpace("guardsecond");
    AtomicInteger decisions = new AtomicInteger();
    doAnswer(invocation -> {
      if (decisions.incrementAndGet() == 2) {
        throw refusal();
      }
      return null;
    }).when(spaceSecurityService).checkActivityDocuments(any(), any(), any());
    ExoSocialActivity template = newActivity(Map.of(DOCUMENT_PARAM, "/Groups/spaces/guardstream/Documents/a.docx"));

    assertThrows(ActivityAttachmentRefusedException.class,
                 () -> activityManager.shareActivity(template,
                                                     original.getId(),
                                                     List.of(firstTarget.getPrettyName(), secondTarget.getPrettyName()),
                                                     new org.exoplatform.services.security.Identity("john")));

    assertEquals(0, activityManager.getActivitiesOfSpaceWithListAccess(identityManager.getOrCreateSpaceIdentity("guardfirst")).getSize());
    assertEquals(0, activityManager.getActivitiesOfSpaceWithListAccess(identityManager.getOrCreateSpaceIdentity("guardsecond")).getSize());
  }

  private Space createSpace(String prettyName) {
    Space space = new Space();
    space.setDisplayName(prettyName);
    space.setPrettyName(prettyName);
    space.setGroupId("/spaces/" + prettyName);
    space.setRegistration(Space.OPEN);
    space.setVisibility(Space.PRIVATE);
    space.setManagers(new String[] { "john" });
    return spaceService.createSpace(space);
  }

  private ExoSocialActivity newActivity(Map<String, String> templateParams) {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("activity");
    activity.setUserId(johnIdentity.getId());
    activity.setPosterId(johnIdentity.getId());
    if (templateParams != null) {
      activity.setTemplateParams(new HashMap<>(templateParams));
    }
    return activity;
  }

  private ActivityAttachmentRefusedException refusal() {
    return new ActivityAttachmentRefusedException(ActivityAttachmentRefusedException.KEPT_INSIDE_ATTACH,
                                                  2L,
                                                  "documentId",
                                                  ActivityAttachmentRefusedException.ATTACH_ACTION);
  }

}
