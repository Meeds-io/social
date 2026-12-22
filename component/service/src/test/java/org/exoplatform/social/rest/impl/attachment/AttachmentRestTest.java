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
package org.exoplatform.social.rest.impl.attachment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;

import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.EntityTag;
import javax.ws.rs.core.Request;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.UriInfo;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.FileAttachmentObject;
import org.exoplatform.social.attachment.model.FileAttachmentResource;
import org.exoplatform.social.attachment.model.FileAttachmentResourceList;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;
import org.exoplatform.social.rest.api.RestUtils;

@RunWith(MockitoJUnitRunner.Silent.class)
public class AttachmentRestTest {

  private static final String        CONTENT_DISPOSITION   = "Content-Disposition";

  private static final String        CONTENT_TYPE_OPTIONS  = "X-Content-Type-Options";

  private static final String        CACHE_CONTROL         = "Cache-Control";

  private static final String        OBJECT_TYPE           = "activity";

  private static final String        OBJECT_ID             = "10";

  private static final String        FILE_ID               = "20";

  private static final List<String>  INLINE_TYPES          = List.of("image/png",
                                                                      "image/jpeg",
                                                                      "image/gif",
                                                                      "image/webp",
                                                                      "application/pdf",
                                                                      "audio/mpeg",
                                                                      "video/mp4",
                                                                      "text/plain",
                                                                      "text/plain; charset=UTF-8",
                                                                      "IMAGE/PNG");

  private static final List<String>  ACTIVE_CONTENT_TYPES = List.of("text/html",
                                                                      "text/html; charset=UTF-8",
                                                                      " Text/HTML",
                                                                      "application/xhtml+xml",
                                                                      "image/svg+xml",
                                                                      "text/xml",
                                                                      "application/xml",
                                                                      "text/javascript",
                                                                      "application/javascript",
                                                                      "application/octet-stream",
                                                                      "image/png, text/html",
                                                                      "");

  @Mock
  private AttachmentService          attachmentService;

  @Mock
  private UriInfo                    uriInfo;

  @Mock
  private Request                    request;

  private AttachmentRest             attachmentRest;

  @Before
  public void setUp() {
    attachmentRest = new AttachmentRest(attachmentService);
    ConversationState.setCurrent(new ConversationState(new Identity("john")));
  }

  @After
  public void tearDown() {
    ConversationState.setCurrent(null);
  }

  @Test
  public void testSaveAttachmentsAnswersAnInvalidImagePropertyWithItsMessageCode() throws Exception {
    FileAttachmentResourceList attachmentList = newAttachmentList();
    when(attachmentService.saveAttachments(attachmentList,
                                           ConversationState.getCurrent()
                                                            .getIdentity())).thenThrow(new IllegalArgumentException("attachment.image.invalidColor"));
    try (MockedStatic<RestUtils> restUtils = mockStatic(RestUtils.class)) {
      restUtils.when(RestUtils::getCurrentUserIdentityId).thenReturn(1L);

      Response response = attachmentRest.saveAttachments(attachmentList);

      assertEquals(400, response.getStatus());
      assertEquals("attachment.image.invalidColor", response.getEntity());
    }
  }

  @Test
  public void testSaveAttachmentsLeavesAnotherRefusalAsItWas() throws Exception {
    FileAttachmentResourceList attachmentList = newAttachmentList();
    NumberFormatException refusal = new NumberFormatException("For input string: \"site\"");
    when(attachmentService.saveAttachments(attachmentList, ConversationState.getCurrent().getIdentity())).thenThrow(refusal);
    try (MockedStatic<RestUtils> restUtils = mockStatic(RestUtils.class)) {
      restUtils.when(RestUtils::getCurrentUserIdentityId).thenReturn(1L);

      assertEquals(refusal, assertThrows(NumberFormatException.class, () -> attachmentRest.saveAttachments(attachmentList)));
    }
  }

  @Test
  public void testCreateAttachmentLeavesAnotherRefusalAsItWas() throws Exception {
    FileAttachmentResource attachmentResource = new FileAttachmentResource();
    attachmentResource.setObjectType(OBJECT_TYPE);
    attachmentResource.setObjectId(OBJECT_ID);
    attachmentResource.setFileAttachmentObject(new FileAttachmentObject());
    Identity identity = ConversationState.getCurrent().getIdentity();
    when(attachmentService.createAttachment(OBJECT_TYPE,
                                            OBJECT_ID,
                                            attachmentResource.getFileAttachmentObject(),
                                            identity)).thenThrow(new NumberFormatException("For input string: \"site\""));
    try (MockedStatic<RestUtils> restUtils = mockStatic(RestUtils.class)) {
      restUtils.when(RestUtils::getCurrentUserAclIdentity).thenReturn(identity);

      Response response = attachmentRest.createAttachment(attachmentResource);

      assertEquals(500, response.getStatus());
      assertNull(response.getEntity());
    }
  }

  @Test
  public void testCreateAttachmentAnswersAnInvalidImagePropertyWithItsMessageCode() throws Exception {
    FileAttachmentResource attachmentResource = new FileAttachmentResource();
    attachmentResource.setObjectType(OBJECT_TYPE);
    attachmentResource.setObjectId(OBJECT_ID);
    attachmentResource.setFileAttachmentObject(new FileAttachmentObject());
    Identity identity = ConversationState.getCurrent().getIdentity();
    when(attachmentService.createAttachment(OBJECT_TYPE,
                                            OBJECT_ID,
                                            attachmentResource.getFileAttachmentObject(),
                                            identity)).thenThrow(new IllegalArgumentException("attachment.image.invalidFrameSize"));
    try (MockedStatic<RestUtils> restUtils = mockStatic(RestUtils.class)) {
      restUtils.when(RestUtils::getCurrentUserAclIdentity).thenReturn(identity);

      Response response = attachmentRest.createAttachment(attachmentResource);

      assertEquals(400, response.getStatus());
      assertEquals("attachment.image.invalidFrameSize", response.getEntity());
    }
  }

  /**
   * The object's attachment plugin decides a deletion as it decides a save:
   * an administrator, whom the endpoint admits, deletes no attachment of an
   * object the plugin lets them write nothing of
   */
  @Test
  public void testDeleteAttachmentIsRefusedWhereTheObjectsPluginRefusesTheWrite() throws Exception {
    Identity identity = ConversationState.getCurrent().getIdentity();
    when(attachmentService.getAttachment(OBJECT_TYPE, OBJECT_ID, "5")).thenReturn(new ObjectAttachmentDetail());
    doThrow(new IllegalAccessException("refused")).when(attachmentService).deleteAttachment(OBJECT_TYPE, OBJECT_ID, "5", identity);
    try (MockedStatic<RestUtils> restUtils = mockStatic(RestUtils.class)) {
      restUtils.when(RestUtils::getCurrentUserAclIdentity).thenReturn(identity);

      Response response = attachmentRest.deleteAttachment(OBJECT_TYPE, OBJECT_ID, "5");

      assertEquals(403, response.getStatus());
      verify(attachmentService, never()).deleteAttachment(OBJECT_TYPE, OBJECT_ID, "5");
    }
  }

  @Test
  public void testDeleteAttachmentDeletesWhereTheObjectsPluginAdmitsTheWrite() throws Exception {
    Identity identity = ConversationState.getCurrent().getIdentity();
    when(attachmentService.getAttachment(OBJECT_TYPE, OBJECT_ID, "5")).thenReturn(new ObjectAttachmentDetail());
    try (MockedStatic<RestUtils> restUtils = mockStatic(RestUtils.class)) {
      restUtils.when(RestUtils::getCurrentUserAclIdentity).thenReturn(identity);

      Response response = attachmentRest.deleteAttachment(OBJECT_TYPE, OBJECT_ID, "5");

      assertEquals(204, response.getStatus());
      // The deletion the user's rights decide, never the unchecked one
      verify(attachmentService).deleteAttachment(OBJECT_TYPE, OBJECT_ID, "5", identity);
      verify(attachmentService, never()).deleteAttachment(OBJECT_TYPE, OBJECT_ID, "5");
    }
  }

  @Test
  public void testDeleteAttachmentOfAnObjectThatIsGoneOrOfNoAttachmentDeletesNothing() throws Exception {
    Identity identity = ConversationState.getCurrent().getIdentity();
    try (MockedStatic<RestUtils> restUtils = mockStatic(RestUtils.class)) {
      restUtils.when(RestUtils::getCurrentUserAclIdentity).thenReturn(identity);

      assertEquals(404, attachmentRest.deleteAttachment(OBJECT_TYPE, OBJECT_ID, "5").getStatus());

      when(attachmentService.getAttachment(OBJECT_TYPE, OBJECT_ID, "5")).thenReturn(new ObjectAttachmentDetail());
      doThrow(new ObjectNotFoundException("gone")).when(attachmentService).deleteAttachment(OBJECT_TYPE, OBJECT_ID, "5", identity);
      assertEquals(404, attachmentRest.deleteAttachment(OBJECT_TYPE, OBJECT_ID, "5").getStatus());
      verify(attachmentService, never()).deleteAttachment(OBJECT_TYPE, OBJECT_ID, "5");
    }
  }

  private FileAttachmentResourceList newAttachmentList() {
    FileAttachmentResourceList attachmentList = new FileAttachmentResourceList();
    attachmentList.setObjectType(OBJECT_TYPE);
    attachmentList.setObjectId(OBJECT_ID);
    return attachmentList;
  }

  @Test
  public void testActiveContentIsAlwaysServedAsDownload() throws Exception {
    for (String mimeType : ACTIVE_CONTENT_TYPES) {
      Response response = serve(mimeType, "page.html", false);

      assertEquals(mimeType, 200, response.getStatus());
      assertTrue(mimeType + " is served as " + response.getMetadata().getFirst(CONTENT_DISPOSITION),
                 disposition(response).startsWith("attachment;"));
    }
  }

  @Test
  public void testActiveContentWithoutTypeIsServedAsDownload() throws Exception {
    Response response = serve(null, "page.html", false);

    assertEquals(200, response.getStatus());
    assertTrue(disposition(response).startsWith("attachment;"));
  }

  @Test
  public void testSafeInlineTypesStayInline() throws Exception {
    for (String mimeType : INLINE_TYPES) {
      Response response = serve(mimeType, "file.bin", false);

      assertEquals(mimeType, 200, response.getStatus());
      assertTrue(mimeType + " is served as " + response.getMetadata().getFirst(CONTENT_DISPOSITION),
                 disposition(response).startsWith("filename="));
    }
  }

  @Test
  public void testDownloadParameterStillForcesDownload() throws Exception {
    for (String mimeType : INLINE_TYPES) {
      Response response = serve(mimeType, "file.bin", true);

      assertTrue(mimeType, disposition(response).startsWith("attachment;"));
    }
  }

  @Test
  public void testFileNameEncodingIsKept() throws Exception {
    assertEquals("attachment; filename=\"my%20page%C3%A9.html\"; filename*=UTF-8''my%20page%C3%A9.html",
                 disposition(serve("text/html", "my pageé.html", false)));
    assertEquals("filename=\"my%20pic%C3%A9.png\"; filename*=UTF-8''my%20pic%C3%A9.png",
                 disposition(serve("image/png", "my picé.png", false)));
  }

  @Test
  public void testContentIsNotSniffed() throws Exception {
    for (String mimeType : ACTIVE_CONTENT_TYPES) {
      assertNoSniff(serve(mimeType, "page.html", false));
    }
    for (String mimeType : INLINE_TYPES) {
      assertNoSniff(serve(mimeType, "file.bin", false));
      assertNoSniff(serve(mimeType, "file.bin", true));
    }
  }

  @Test
  public void testNotModifiedAnswerIsNotSniffedAndKeepsTheDisposition() throws Exception {
    stubAttachment("text/html", "page.html");
    when(request.evaluatePreconditions(any(EntityTag.class))).thenAnswer(invocation -> Response.notModified(invocation.getArgument(0,
                                                                                                                                      EntityTag.class)));

    Response response = attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, OBJECT_ID, FILE_ID, null, "0x0", false, null, null);

    assertEquals(304, response.getStatus());
    assertNoSniff(response);
    assertTrue(disposition(response).startsWith("attachment;"));
  }

  @Test
  public void testRefusalsAreNotSniffed() throws Exception {
    assertNoSniff(attachmentRest.getAttachment(uriInfo, request, " ", OBJECT_ID, FILE_ID, null, "0x0", false, null, null), 400);
    assertNoSniff(attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, " ", FILE_ID, null, "0x0", false, null, null), 400);

    when(attachmentService.getAttachment(anyString(), anyString(), anyString(), any(Identity.class))).thenReturn(null);
    assertNoSniff(attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, OBJECT_ID, FILE_ID, null, "0x0", false, null, null), 404);

    when(attachmentService.getAttachment(anyString(), anyString(), anyString(), any(Identity.class))).thenThrow(new IllegalAccessException());
    assertNoSniff(attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, OBJECT_ID, FILE_ID, null, "0x0", false, null, null), 401);

    when(attachmentService.getAttachment(anyString(), anyString(), anyString(), any(Identity.class))).thenThrow(new ObjectNotFoundException("none"));
    assertNoSniff(attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, OBJECT_ID, FILE_ID, null, "0x0", false, null, null), 404);
  }

  @Test
  public void testBlankFileIdIsRefusedBeforeAnyLookup() throws Exception {
    stubAttachment("image/png", "pic.png");

    for (String fileId : new String[] { null, "", " " }) {
      assertNoSniff(attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, OBJECT_ID, fileId, null, "0x0", false, null, null), 400);
    }

    verify(attachmentService, never()).getAttachment(anyString(), anyString(), nullable(String.class), any(Identity.class));
    verify(attachmentService, never()).getAttachmentInputStream(anyString(),
                                                                anyString(),
                                                                nullable(String.class),
                                                                anyString(),
                                                                any(Identity.class));
  }

  @Test
  public void testContentReadingFailureIsNotSniffed() throws Exception {
    stubAttachment("image/png", "pic.png");
    when(attachmentService.getAttachmentInputStream(anyString(), anyString(), anyString(), anyString(), any(Identity.class))).thenThrow(new IOException("unreadable"));

    assertNoSniff(attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, OBJECT_ID, FILE_ID, null, "0x0", false, null, null), 500);
  }

  @Test
  public void testDownloadIsPrivateAndRevalidatedAtEachRequest() throws Exception {
    for (String mimeType : INLINE_TYPES) {
      for (String lastModified : new String[] { null, "1700000000000" }) {
        for (boolean download : new boolean[] { false, true }) {
          Response response = serve(mimeType, "file.bin", download, lastModified);

          assertEquals(200, response.getStatus());
          assertPrivateAndRevalidated(response);
        }
      }
    }
    assertPrivateAndRevalidated(serve("text/html", "page.html", false, "1700000000000"));
  }

  @Test
  public void testNotModifiedAnswerIsPrivateAndRevalidated() throws Exception {
    stubAttachment("image/png", "pic.png");
    when(request.evaluatePreconditions(any(EntityTag.class))).thenAnswer(invocation -> Response.notModified(invocation.getArgument(0,
                                                                                                                                      EntityTag.class)));

    Response response = attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, OBJECT_ID, FILE_ID, "1700000000000", "0x0", false, null, null);

    assertEquals(304, response.getStatus());
    assertPrivateAndRevalidated(response);
  }

  @Test
  public void testRefusedReaderIsNeverAnsweredNotModified() throws Exception {
    when(request.evaluatePreconditions(any(EntityTag.class))).thenAnswer(invocation -> Response.notModified(invocation.getArgument(0,
                                                                                                                                      EntityTag.class)));

    when(attachmentService.getAttachment(anyString(), anyString(), anyString(), any(Identity.class))).thenThrow(new IllegalAccessException());
    Response response = attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, OBJECT_ID, FILE_ID, "1700000000000", "0x0", false, null, null);
    assertEquals(401, response.getStatus());

    when(attachmentService.getAttachment(anyString(), anyString(), anyString(), any(Identity.class))).thenThrow(new ObjectNotFoundException("none"));
    response = attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, OBJECT_ID, FILE_ID, "1700000000000", "0x0", false, null, null);
    assertEquals(404, response.getStatus());

    verify(request, never()).evaluatePreconditions(nullable(EntityTag.class));
  }

  private Response serve(String mimeType, String fileName, boolean download) throws Exception {
    return serve(mimeType, fileName, download, null);
  }

  private Response serve(String mimeType, String fileName, boolean download, String lastModified) throws Exception {
    stubAttachment(mimeType, fileName);
    return attachmentRest.getAttachment(uriInfo, request, OBJECT_TYPE, OBJECT_ID, FILE_ID, lastModified, "0x0", download, null, null);
  }

  private void stubAttachment(String mimeType, String fileName) throws Exception {
    ObjectAttachmentDetail detail = new ObjectAttachmentDetail(FILE_ID, fileName, mimeType, 4, 1000L, "john");
    when(attachmentService.getAttachment(anyString(), anyString(), anyString(), any(Identity.class))).thenReturn(detail);
    when(attachmentService.getAttachmentInputStream(anyString(), anyString(), anyString(), anyString(), any(Identity.class))).thenReturn(new ByteArrayInputStream(new byte[] { 1, 2, 3, 4 }));
  }

  private String disposition(Response response) {
    return String.valueOf(response.getMetadata().getFirst(CONTENT_DISPOSITION));
  }

  private void assertPrivateAndRevalidated(Response response) {
    Object header = response.getMetadata().getFirst(CACHE_CONTROL);
    assertNotNull("No " + CACHE_CONTROL + " header", header);
    if (header instanceof CacheControl cacheControl) {
      assertTrue("Not private", cacheControl.isPrivate());
      assertTrue("Not revalidated", cacheControl.isNoCache());
      assertEquals("max-age", -1, cacheControl.getMaxAge());
      assertEquals("s-maxage", -1, cacheControl.getSMaxAge());
    } else {
      String value = header.toString();
      assertTrue(value, value.contains("private"));
      assertTrue(value, value.contains("no-cache"));
      assertFalse(value, value.contains("public"));
      assertFalse(value, value.contains("max-age"));
    }
    assertNull("An Expires header gives the answer a freshness lifetime", response.getMetadata().getFirst("Expires"));
    assertNotNull("The answer cannot be revalidated without its ETag", response.getMetadata().getFirst("ETag"));
  }

  private void assertNoSniff(Response response, int status) {
    assertEquals(status, response.getStatus());
    assertNoSniff(response);
  }

  private void assertNoSniff(Response response) {
    assertEquals("nosniff", response.getMetadata().getFirst(CONTENT_TYPE_OPTIONS));
  }

}
