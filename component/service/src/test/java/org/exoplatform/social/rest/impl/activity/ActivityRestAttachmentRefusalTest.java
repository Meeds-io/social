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
package org.exoplatform.social.rest.impl.activity;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.slf4j.LoggerFactory;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.services.rest.impl.ContainerResponse;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.service.test.AbstractResourceTest;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.meeds.social.space.security.SpaceSecurityAudit;
import io.meeds.social.space.security.exception.ActivityAttachmentRefusedException;
import io.meeds.social.space.security.exception.ActivityDocumentsCheckFailedException;

/**
 * Each endpoint that posts, comments, edits or shares answers a refused
 * attachment (eXip 7.3.0.51, D-19) with 403 and its message code, and records
 * it on the REST channel, ahead of its other answers; and answers documents
 * that could not be checked with 500 and the failure's message code.
 */
public class ActivityRestAttachmentRefusalTest extends AbstractResourceTest {

  private static final String         ACTIVITY_ID = "1";

  private static final String         COMMENT_ID  = "5";

  private static final String         AUDIT_LINE  =
                                                 "event=ACTION_REFUSED space=2 document=doc1 action=attach actor=root channel=REST";

  private ActivityRest                activityRest;

  private ActivityManager             activityManager;

  private Logger                      auditLogger;

  private Level                       auditLevel;

  private ListAppender<ILoggingEvent> auditAppender;

  @Override
  public void setUp() throws Exception {
    super.setUp();
    activityManager = mock(ActivityManager.class);
    SpaceService spaceService = getContainer().getComponentInstanceOfType(SpaceService.class);
    activityRest = new ActivityRest(activityManager, identityManager, spaceService, null);
    registry(activityRest);
    ExoContainerContext.setCurrentContainer(getContainer());
    auditLogger = (Logger) LoggerFactory.getLogger(SpaceSecurityAudit.LOGGER_NAME);
    auditLevel = auditLogger.getLevel();
    auditLogger.setLevel(Level.INFO);
    auditAppender = new ListAppender<>();
    auditAppender.start();
    auditLogger.addAppender(auditAppender);
    restartTransaction();
    begin();
    startSessionAs("root");
  }

  @Override
  public void tearDown() throws Exception {
    auditLogger.detachAppender(auditAppender);
    auditLogger.setLevel(auditLevel);
    end();
    super.tearDown();
    removeResource(activityRest.getClass());
  }

  public void testAPostInASpaceIsRefused() throws Exception {
    assertRefused(postInASpace("attachRefusalStream", refusal()));
  }

  public void testAPostInASpaceWhoseDocumentsCannotBeCheckedFails() throws Exception {
    assertCheckFailed(postInASpace("attachCheckFailedStream", checkFailure()));
  }

  public void testAPostInTheUserStreamIsRefused() throws Exception {
    assertRefused(postInTheUserStream(refusal()));
  }

  public void testAPostInTheUserStreamWhoseDocumentsCannotBeCheckedFails() throws Exception {
    assertCheckFailed(postInTheUserStream(checkFailure()));
  }

  public void testAnActivityUpdateIsRefused() throws Exception {
    assertRefused(updateActivity(refusal()));
  }

  public void testAnActivityUpdateWhoseDocumentsCannotBeCheckedFails() throws Exception {
    assertCheckFailed(updateActivity(checkFailure()));
  }

  public void testACommentIsRefused() throws Exception {
    assertRefused(comment(refusal()));
  }

  public void testACommentWhoseDocumentsCannotBeCheckedFails() throws Exception {
    assertCheckFailed(comment(checkFailure()));
  }

  public void testACommentUpdateIsRefused() throws Exception {
    assertRefused(updateComment(refusal()));
  }

  public void testACommentUpdateWhoseDocumentsCannotBeCheckedFails() throws Exception {
    assertCheckFailed(updateComment(checkFailure()));
  }

  public void testAShareIsRefused() throws Exception {
    assertRefused(share(refusal()));
  }

  public void testAShareWhoseDocumentsCannotBeCheckedFails() throws Exception {
    assertCheckFailed(share(checkFailure()));
  }

  /**
   * Unhiding cannot be refused, the stored version carrying the same
   * documents, but a failed check answers as on the other paths. Mutant: the
   * unhide's catch removed
   */
  public void testAnUnhideWhoseDocumentsCannotBeCheckedFails() throws Exception {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setId(ACTIVITY_ID);
    activity.isHidden(true);
    when(activityManager.getActivity(ACTIVITY_ID)).thenReturn(activity);
    when(activityManager.isActivityEditable(any(), any())).thenReturn(true);
    doThrow(checkFailure()).when(activityManager).updateActivity(any(ExoSocialActivity.class), eq(true));

    assertCheckFailed(getResponse("PUT", getURLResource("activities/" + ACTIVITY_ID + "/unhide"), ""));
  }

  private ContainerResponse postInASpace(String spaceName, RuntimeException failure) throws Exception {
    Space space = new Space();
    space.setDisplayName(spaceName);
    space.setPrettyName(spaceName);
    space.setRegistration(Space.VALIDATION);
    space.setVisibility(Space.PRIVATE);
    space = getContainer().getComponentInstanceOfType(SpaceService.class).createSpace(space, "root");
    restartTransaction();
    when(activityManager.canPostActivityInStream(any(), any())).thenReturn(true);
    doThrow(failure).when(activityManager).saveActivityNoReturn(any(Identity.class), any(ExoSocialActivity.class));

    return getResponse("POST", getURLResource("activities?spaceId=" + space.getId()), "{\"title\":\"post\"}");
  }

  private ContainerResponse postInTheUserStream(RuntimeException failure) throws Exception {
    when(activityManager.canPostActivityInStream(any(), any())).thenReturn(true);
    doThrow(failure).when(activityManager).saveActivityNoReturn(any(Identity.class), any(ExoSocialActivity.class));

    return getResponse("POST", getURLResource("activities"), "{\"title\":\"post\"}");
  }

  private ContainerResponse updateActivity(RuntimeException failure) throws Exception {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setId(ACTIVITY_ID);
    when(activityManager.getActivity(ACTIVITY_ID)).thenReturn(activity);
    when(activityManager.isActivityEditable(any(), any())).thenReturn(true);
    doThrow(failure).when(activityManager).updateActivity(any(ExoSocialActivity.class), eq(true));

    return getResponse("PUT", getURLResource("activities/" + ACTIVITY_ID), "{\"title\":\"edit\"}");
  }

  private ContainerResponse comment(RuntimeException failure) throws Exception {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setId(ACTIVITY_ID);
    when(activityManager.getActivity(ACTIVITY_ID)).thenReturn(activity);
    when(activityManager.isActivityViewable(any(), any())).thenReturn(true);
    doThrow(failure).when(activityManager).saveComment(any(ExoSocialActivity.class), any(ExoSocialActivity.class));

    return getResponse("POST", getURLResource("activities/" + ACTIVITY_ID + "/comments"), "{\"title\":\"comment\"}");
  }

  private ContainerResponse updateComment(RuntimeException failure) throws Exception {
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setId(COMMENT_ID);
    comment.isComment(true);
    comment.setParentId(ACTIVITY_ID);
    when(activityManager.getActivity(COMMENT_ID)).thenReturn(comment);
    when(activityManager.isActivityEditable(any(), any())).thenReturn(true);
    doThrow(failure).when(activityManager).updateActivity(any(ExoSocialActivity.class), eq(true));

    return getResponse("PUT",
                       getURLResource("activities/" + ACTIVITY_ID + "/comments"),
                       "{\"id\":\"" + COMMENT_ID + "\",\"title\":\"edit\"}");
  }

  private ContainerResponse share(RuntimeException failure) throws Exception {
    when(activityManager.shareActivity(any(), eq(ACTIVITY_ID), anyList(), any())).thenThrow(failure);

    return getResponse("POST",
                       getURLResource("activities/" + ACTIVITY_ID + "/share"),
                       "{\"title\":\"share\",\"targetSpaces\":[\"other\"]}");
  }

  private void assertRefused(ContainerResponse response) {
    assertNotNull(response);
    assertEquals(403, response.getStatus());
    assertEquals(ActivityAttachmentRefusedException.KEPT_INSIDE_ATTACH, response.getEntity());
    assertEquals(List.of(AUDIT_LINE), auditAppender.list.stream().map(ILoggingEvent::getFormattedMessage).toList());
  }

  /**
   * Nothing stored, the failure named by its code in the body, and nothing
   * recorded as a refusal. Mutant: a call site's catch removed
   */
  private void assertCheckFailed(ContainerResponse response) {
    assertNotNull(response);
    assertEquals(500, response.getStatus());
    assertEquals(ActivityDocumentsCheckFailedException.MESSAGE_CODE, response.getEntity());
    assertEquals(List.of(), auditAppender.list);
  }

  private ActivityDocumentsCheckFailedException checkFailure() {
    return new ActivityDocumentsCheckFailedException(new IllegalStateException("No shared bean found"));
  }

  private ActivityAttachmentRefusedException refusal() {
    return new ActivityAttachmentRefusedException(ActivityAttachmentRefusedException.KEPT_INSIDE_ATTACH,
                                                  2L,
                                                  "doc1",
                                                  ActivityAttachmentRefusedException.ATTACH_ACTION);
  }

}
