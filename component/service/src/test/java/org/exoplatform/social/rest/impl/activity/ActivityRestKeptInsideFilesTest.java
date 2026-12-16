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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.services.rest.impl.ContainerResponse;
import org.exoplatform.services.rest.tools.DummyContainerResponseWriter;
import org.exoplatform.social.core.BaseActivityProcessorPlugin;
import org.exoplatform.social.core.activity.model.ActivityFile;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.storage.api.ActivityStorage;
import org.exoplatform.social.core.storage.api.IdentityStorage;
import org.exoplatform.social.core.storage.cache.CachedActivityStorage;
import org.exoplatform.social.rest.api.EntityBuilder;
import org.exoplatform.social.rest.api.RestProperties;
import org.exoplatform.social.rest.entity.DataEntity;
import org.exoplatform.social.service.test.AbstractResourceTest;

import io.meeds.social.space.security.model.SpaceSecuritySettings;
import io.meeds.social.space.security.service.SpaceSecurityService;

/**
 * Pins the "keep documents inside" flag an activity's files carry in the REST
 * answer (eXIP 7.3.0.51, US6; note 55892 §4.2): it is set on a copy of each
 * file at answer time, from the cached space, and the activity ETag hashes it,
 * so that a change of the setting reaches the next answer and the next
 * conditional request whatever the activity cache holds.
 */
public class ActivityRestKeptInsideFilesTest extends AbstractResourceTest {

  private static final String  FILE_SPACE_PARAM = "keptInsideTestFileSpaceId";

  private static final String  DOC_PATH         = "/Groups/spaces/test/Documents/report.docx";

  private ActivityRest         activityRest;

  private IdentityStorage      identityStorage;

  private ActivityManager      activityManager;

  private ActivityStorage      activityStorage;

  private SpaceService         spaceService;

  private SpaceSecurityService spaceSecurityService;

  private FileOfSpaceProcessor fileOfSpaceProcessor;

  private Identity             rootIdentity;

  @Override
  public void setUp() throws Exception {
    super.setUp();
    identityStorage = getContainer().getComponentInstanceOfType(IdentityStorage.class);
    activityManager = getContainer().getComponentInstanceOfType(ActivityManager.class);
    activityStorage = getContainer().getComponentInstanceOfType(ActivityStorage.class);
    spaceService = getContainer().getComponentInstanceOfType(SpaceService.class);
    spaceSecurityService = getContainer().getComponentInstanceOfType(SpaceSecurityService.class);
    assertNotNull(spaceSecurityService);
    // the answer must leave the instance the activity cache holds unmarked: the cache is under test
    assertTrue(activityStorage instanceof CachedActivityStorage);
    rootIdentity = new Identity("organization", "root");
    identityStorage.saveIdentity(rootIdentity);
    fileOfSpaceProcessor = new FileOfSpaceProcessor();
    activityManager.addProcessor(fileOfSpaceProcessor);
    activityRest = new ActivityRest(activityManager, identityManager, spaceService, null);
    registry(activityRest);
    ExoContainerContext.setCurrentContainer(getContainer());
    restartTransaction();
    begin();
  }

  @Override
  public void tearDown() throws Exception {
    activityStorage.getActivityProcessors().remove(fileOfSpaceProcessor);
    end();
    super.tearDown();
    removeResource(activityRest.getClass());
  }

  public void testAnswerMarksACopyOfEachFileAndLeavesTheCachedFileUnmarked() throws Exception {
    startSessionAs("root");
    Space streamSpace = createSpace("keptInsideStreamOne");
    Space documentSpace = createSpace("keptInsideDocumentsOne");
    keepDocumentsInside(documentSpace, true);
    ExoSocialActivity activity = postActivity(streamSpace, documentSpace);

    ActivityFile answeredFile = getAnsweredFile(activity.getId(), "");

    assertTrue(answeredFile.isKeptInsideSpace());
    assertTrue(answeredFile instanceof DocPathFile);
    assertEquals(DOC_PATH, ((DocPathFile) answeredFile).getDocPath());
    assertEquals(documentSpace.getId(), answeredFile.getSpaceId());
    ActivityFile cachedFile = activityManager.getActivity(activity.getId()).getFiles().get(0);
    assertNotSame(cachedFile, answeredFile);
    assertFalse(cachedFile.isKeptInsideSpace());
  }

  public void testAnswerFollowsASettingChangeWhileTheCacheHoldsTheActivity() throws Exception {
    startSessionAs("root");
    Space streamSpace = createSpace("keptInsideStreamTwo");
    Space documentSpace = createSpace("keptInsideDocumentsTwo");
    ExoSocialActivity activity = postActivity(streamSpace, documentSpace);
    assertFalse(getAnsweredFile(activity.getId(), "").isKeptInsideSpace());

    keepDocumentsInside(documentSpace, true);

    assertTrue(getAnsweredFile(activity.getId(), "").isKeptInsideSpace());
    keepDocumentsInside(documentSpace, false);
    assertFalse(getAnsweredFile(activity.getId(), "").isKeptInsideSpace());
  }

  public void testCommentAnswerMarksItsFile() throws Exception {
    startSessionAs("root");
    Space streamSpace = createSpace("keptInsideStreamThree");
    Space documentSpace = createSpace("keptInsideDocumentsThree");
    keepDocumentsInside(documentSpace, true);
    ExoSocialActivity activity = postActivity(streamSpace, null);
    ExoSocialActivity comment = postComment(activity, documentSpace);

    ActivityFile answeredFile = getAnsweredFile(comment.getId(), "");

    assertTrue(answeredFile.isKeptInsideSpace());
    assertTrue(answeredFile instanceof DocPathFile);
    assertFalse(activityManager.getActivity(comment.getId()).getFiles().get(0).isKeptInsideSpace());
  }

  public void testFileOfNoSpaceIsNotMarked() throws Exception {
    startSessionAs("root");
    Space streamSpace = createSpace("keptInsideStreamFour");
    keepDocumentsInside(streamSpace, true);
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("activity with a personal document");
    activity.setPosterId(rootIdentity.getId());
    activity.setUserId(rootIdentity.getId());
    activity.setTemplateParams(new HashMap<>(Map.of(FILE_SPACE_PARAM, FileOfSpaceProcessor.NO_SPACE)));
    activityManager.saveActivityNoReturn(getSpaceIdentity(streamSpace), activity);
    restartTransaction();

    ActivityFile answeredFile = getAnsweredFile(activity.getId(), "");

    assertNull(answeredFile.getSpaceId());
    assertFalse(answeredFile.isKeptInsideSpace());
  }

  public void testConditionalGetAnswers200AfterAChangeOnTheSpaceOfTheActivityFile() throws Exception {
    startSessionAs("root");
    Space streamSpace = createSpace("keptInsideStreamFive");
    Space documentSpace = createSpace("keptInsideDocumentsFive");
    ExoSocialActivity activity = postActivity(streamSpace, documentSpace);
    String path = "activities/" + activity.getId() + "?expand=";
    Map<String, List<String>> headers = revalidationHeaders(path);
    assertEquals(304, conditionalGet(path, headers).getStatus());

    keepDocumentsInside(documentSpace, true);

    ContainerResponse response = conditionalGet(path, headers);
    assertEquals(200, response.getStatus());
    assertTrue(getFiles((DataEntity) response.getEntity()).get(0).isKeptInsideSpace());
  }

  public void testConditionalGetAnswers200AfterAChangeOnTheSpaceOfTheSharedOriginalFile() throws Exception {
    startSessionAs("root");
    Space sharingSpace = createSpace("keptInsideSharingSix");
    Space originalSpace = createSpace("keptInsideOriginalSix");
    Space documentSpace = createSpace("keptInsideDocumentsSix");
    ExoSocialActivity original = postActivity(originalSpace, documentSpace);
    ExoSocialActivity shared = postSharedActivity(sharingSpace, original);
    String path = "activities/" + shared.getId() + "?expand=" + RestProperties.SHARED;
    Map<String, List<String>> headers = revalidationHeaders(path);
    assertEquals(304, conditionalGet(path, headers).getStatus());

    keepDocumentsInside(documentSpace, true);

    ContainerResponse response = conditionalGet(path, headers);
    assertEquals(200, response.getStatus());
    DataEntity originalEntity = (DataEntity) ((DataEntity) response.getEntity()).get("originalActivity");
    assertTrue(getFiles(originalEntity).get(0).isKeptInsideSpace());
  }

  public void testConditionalGetAnswers200AfterAChangeOnTheStreamSpaceOfAPreviewCommentFile() throws Exception {
    startSessionAs("root");
    Space streamSpace = createSpace("keptInsideStreamSeven");
    ExoSocialActivity activity = postActivity(streamSpace, null);
    postComment(activity, streamSpace);
    String path = "activities/" + activity.getId() + "?expand=" + EntityBuilder.COMMENTS_PREVIEW_TYPE;
    Map<String, List<String>> headers = revalidationHeaders(path);
    assertEquals(304, conditionalGet(path, headers).getStatus());

    keepDocumentsInside(streamSpace, true);

    ContainerResponse response = conditionalGet(path, headers);
    assertEquals(200, response.getStatus());
    assertTrue(getFiles(getPreviewComment((DataEntity) response.getEntity())).get(0).isKeptInsideSpace());
  }

  public void testConditionalGetAnswers200AfterAChangeOnTheStreamSpaceOfTheSharedOriginal() throws Exception {
    startSessionAs("root");
    Space sharingSpace = createSpace("keptInsideSharingEight");
    Space originalSpace = createSpace("keptInsideOriginalEight");
    ExoSocialActivity original = postActivity(originalSpace, null);
    postComment(original, originalSpace);
    ExoSocialActivity shared = postSharedActivity(sharingSpace, original);
    String path = "activities/" + shared.getId() + "?expand=" + RestProperties.SHARED + "," + EntityBuilder.COMMENTS_PREVIEW_TYPE;
    Map<String, List<String>> headers = revalidationHeaders(path);
    assertEquals(304, conditionalGet(path, headers).getStatus());

    keepDocumentsInside(originalSpace, true);

    ContainerResponse response = conditionalGet(path, headers);
    assertEquals(200, response.getStatus());
    DataEntity originalEntity = (DataEntity) ((DataEntity) response.getEntity()).get("originalActivity");
    assertTrue(getFiles(getPreviewComment(originalEntity)).get(0).isKeptInsideSpace());
  }

  private Map<String, List<String>> revalidationHeaders(String path) throws Exception {
    ContainerResponse response = service("GET", getURLResource(path), "", null, null);
    assertEquals(200, response.getStatus());
    Object eTag = response.getHttpHeaders().getFirst("etag");
    assertNotNull(eTag);
    Map<String, List<String>> headers = new HashMap<>();
    headers.put("if-none-match", Collections.singletonList(eTag.toString()));
    return headers;
  }

  private ContainerResponse conditionalGet(String path, Map<String, List<String>> headers) throws Exception {
    return service("GET", getURLResource(path), "", headers, null, new DummyContainerResponseWriter());
  }

  private ActivityFile getAnsweredFile(String activityId, String expand) throws Exception {
    ContainerResponse response = service("GET",
                                         getURLResource("activities/" + activityId + "?expand=" + expand),
                                         "",
                                         null,
                                         null);
    assertEquals(200, response.getStatus());
    List<ActivityFile> files = getFiles((DataEntity) response.getEntity());
    assertEquals(1, files.size());
    return files.get(0);
  }

  @SuppressWarnings("unchecked")
  private DataEntity getPreviewComment(DataEntity activityEntity) {
    List<DataEntity> comments = (List<DataEntity>) activityEntity.get("comments");
    assertNotNull(comments);
    assertEquals(1, comments.size());
    return comments.get(0);
  }

  @SuppressWarnings("unchecked")
  private List<ActivityFile> getFiles(DataEntity activityEntity) {
    return (List<ActivityFile>) activityEntity.get("files");
  }

  private ExoSocialActivity postActivity(Space streamSpace, Space documentSpace) {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("activity of " + streamSpace.getPrettyName());
    activity.setPosterId(rootIdentity.getId());
    activity.setUserId(rootIdentity.getId());
    if (documentSpace != null) {
      activity.setTemplateParams(new HashMap<>(Map.of(FILE_SPACE_PARAM, documentSpace.getId())));
    }
    activityManager.saveActivityNoReturn(getSpaceIdentity(streamSpace), activity);
    restartTransaction();
    return activityManager.getActivity(activity.getId());
  }

  private ExoSocialActivity postComment(ExoSocialActivity activity, Space documentSpace) {
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("comment with a document");
    comment.setPosterId(rootIdentity.getId());
    comment.setUserId(rootIdentity.getId());
    comment.setTemplateParams(new HashMap<>(Map.of(FILE_SPACE_PARAM, documentSpace.getId())));
    activityManager.saveComment(activity, comment);
    restartTransaction();
    return activityManager.getActivity(comment.getId());
  }

  private ExoSocialActivity postSharedActivity(Space sharingSpace, ExoSocialActivity original) {
    ExoSocialActivity shared = new ExoSocialActivityImpl();
    shared.setTitle("shared activity");
    shared.setType("sharecontents:spaces");
    shared.setPosterId(rootIdentity.getId());
    shared.setUserId(rootIdentity.getId());
    shared.setTemplateParams(new HashMap<>(Map.of(ActivityManager.SHARED_ACTIVITY_ID_PARAM, original.getId())));
    activityManager.saveActivityNoReturn(getSpaceIdentity(sharingSpace), shared);
    restartTransaction();
    return activityManager.getActivity(shared.getId());
  }

  private void keepDocumentsInside(Space space, boolean keepInside) throws Exception {
    spaceSecurityService.updateSettings(Long.parseLong(space.getId()), new SpaceSecuritySettings(null, keepInside, null), "root");
    restartTransaction();
  }

  private Identity getSpaceIdentity(Space space) {
    return identityManager.getOrCreateIdentity(SpaceIdentityProvider.NAME, space.getPrettyName());
  }

  private Space createSpace(String prettyName) {
    Space space = new Space();
    space.setDisplayName(prettyName);
    space.setPrettyName(prettyName);
    space.setRegistration(Space.VALIDATION);
    space.setVisibility(Space.PRIVATE);
    space.setDescription("space " + prettyName);
    Space createdSpace = spaceService.createSpace(space, "root");
    restartTransaction();
    return createdSpace;
  }

  /**
   * A file of the documents add-on, as ecms's attachment processor builds it:
   * a subclass carrying the document's path, which the answer's copy keeps.
   */
  public static class DocPathFile extends ActivityFile {

    private static final long serialVersionUID = 1L;

    private String            docPath;

    public String getDocPath() {
      return docPath;
    }

    public void setDocPath(String docPath) {
      this.docPath = docPath;
    }
  }

  /**
   * Gives an activity or a comment carrying {@link #FILE_SPACE_PARAM} one file
   * whose document lies in that space, as ecms's attachment processor does at
   * load time, before the activity cache stores the activity.
   */
  public static class FileOfSpaceProcessor extends BaseActivityProcessorPlugin {

    static final String NO_SPACE = "none";

    public FileOfSpaceProcessor() {
      super(priorityParams());
      // the processors are kept sorted by priority, then by name
      setName("keptInsideTestFileOfSpaceProcessor");
    }

    @Override
    public void processActivity(ExoSocialActivity activity) {
      String spaceId = activity.getTemplateParams() == null ? null : activity.getTemplateParams().get(FILE_SPACE_PARAM);
      if (StringUtils.isBlank(spaceId)) {
        return;
      }
      DocPathFile file = new DocPathFile();
      file.setId("file-" + spaceId);
      file.setName("report.docx");
      file.setDocPath(DOC_PATH);
      file.setSpaceId(NO_SPACE.equals(spaceId) ? null : spaceId);
      List<ActivityFile> files = new ArrayList<>();
      files.add(file);
      activity.setFiles(files);
    }

    private static InitParams priorityParams() {
      InitParams params = new InitParams();
      ValueParam priority = new ValueParam();
      priority.setName("priority");
      priority.setValue("97");
      params.addParameter(priority);
      return params;
    }
  }
}
