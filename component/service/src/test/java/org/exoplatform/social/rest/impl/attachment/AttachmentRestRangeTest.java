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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.NoSuchFileException;
import java.util.Arrays;
import java.util.List;

import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.EntityTag;
import javax.ws.rs.core.Request;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.StreamingOutput;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.services.FileNotReadyException;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;

/**
 * The answers of the address of an attached file: the whole file, a single
 * range of it, and what a cache may keep of each answer.
 */
@RunWith(MockitoJUnitRunner.class)
public class AttachmentRestRangeTest {

  private static final String TYPE     = "contentBlock";

  private static final String OBJECT   = "block";

  private static final String FILE     = "5";

  private static final long   UPDATED  = 1234L;

  private static final String TAG      = Long.valueOf(UPDATED).hashCode() + "-0x0";

  private static final byte[] CONTENT  = new byte[1000];

  @Mock
  private AttachmentService   attachmentService;

  @Mock
  private Request             request;

  private final Identity      identity = new Identity("john");

  private CountingInputStream stream;

  private AttachmentRest      attachmentRest;

  @Before
  public void setUp() throws Exception {
    for (int i = 0; i < CONTENT.length; i++) {
      CONTENT[i] = (byte) i;
    }
    stream = new CountingInputStream(CONTENT);
    ConversationState.setCurrent(new ConversationState(identity));
    attachmentRest = new AttachmentRest(attachmentService);
    lenient().when(attachmentService.getAttachment(TYPE, OBJECT, FILE, identity)).thenReturn(detail("video/mp4"));
    lenient().when(attachmentService.getAttachmentInputStream(TYPE, OBJECT, FILE, "0x0", identity)).thenReturn(stream);
  }

  @After
  public void tearDown() {
    ConversationState.setCurrent(null);
  }

  @Test
  public void theWholeFileSaysItAcceptsRangesAndIsRevalidatedByTheUsersCache() throws Exception {
    Response response = get(null, null);

    assertEquals(200, response.getStatus());
    assertSame(stream, response.getEntity());
    assertEquals("bytes", header(response, "Accept-Ranges"));
    assertNull(header(response, "Content-Range"));
    assertEquals(new EntityTag(TAG), response.getMetadata().getFirst("ETag"));
    CacheControl cacheControl = cacheControl(response);
    assertTrue(cacheControl.isPrivate());
    assertTrue(cacheControl.isNoCache());
    assertEquals(-1, cacheControl.getMaxAge());
  }

  @Test
  public void theFileOfAPublicObjectMayBeKeptByASharedCache() throws Exception {
    when(attachmentService.isPublic(TYPE, OBJECT)).thenReturn(true);

    CacheControl cacheControl = cacheControl(get(null, null));

    assertFalse(cacheControl.isPrivate());
    assertEquals(7 * 86400, cacheControl.getMaxAge());
  }

  @Test
  public void aRangeInsideTheFileIsAnsweredAlone() throws Exception {
    Response response = get("bytes=100-299", null);

    assertEquals(206, response.getStatus());
    assertEquals("bytes 100-299/1000", header(response, "Content-Range"));
    assertEquals("200", header(response, "Content-Length"));
    assertEquals("bytes", header(response, "Accept-Ranges"));
    assertEquals("video/mp4", header(response, "Content-Type"));
    assertArrayEquals(Arrays.copyOfRange(CONTENT, 100, 300), body(response));
    assertTrue(stream.closed);
    assertTrue(cacheControl(response).isPrivate());
    assertTrue(cacheControl(response).isNoCache());
    assertEquals(-1, cacheControl(response).getMaxAge());
  }

  @Test
  public void anOpenEndedRangeIsAnsweredToTheEnd() throws Exception {
    Response response = get("bytes=900-", null);

    assertEquals(206, response.getStatus());
    assertEquals("bytes 900-999/1000", header(response, "Content-Range"));
    assertArrayEquals(Arrays.copyOfRange(CONTENT, 900, 1000), body(response));
  }

  @Test
  public void aSuffixRangeIsAnsweredFromTheEnd() throws Exception {
    Response response = get("bytes=-10", null);

    assertEquals(206, response.getStatus());
    assertEquals("bytes 990-999/1000", header(response, "Content-Range"));
    assertArrayEquals(Arrays.copyOfRange(CONTENT, 990, 1000), body(response));
  }

  @Test
  public void aRangeOutsideTheFileIsRefusedWithTheFileSizeAndReadsNothing() throws Exception {
    Response response = get("bytes=1000-", null);

    assertEquals(416, response.getStatus());
    assertEquals("bytes */1000", header(response, "Content-Range"));
    assertNoCache(response);
    verify(attachmentService, never()).getAttachmentInputStream(any(), any(), any(), any(), any());
  }

  @Test
  public void aRangeAskedForAnotherTagThanTheFilesIsAnsweredWithTheWholeFile() throws Exception {
    Response stale = get("bytes=100-299", "\"0-0x0\"");

    assertEquals(200, stale.getStatus());
    assertSame(stream, stale.getEntity());

    Response current = get("bytes=100-299", "\"" + TAG + "\"");

    assertEquals(206, current.getStatus());
  }

  @Test
  public void severalRangesAreAnsweredWithTheWholeFile() throws Exception {
    Response response = get("bytes=0-99,200-299", null);

    assertEquals(200, response.getStatus());
    assertSame(stream, response.getEntity());
  }

  @Test
  public void aResizedImageAcceptsNoRange() throws Exception {
    when(attachmentService.getAttachment(TYPE, OBJECT, FILE, identity)).thenReturn(detail("image/png"));
    when(attachmentService.getAttachmentInputStream(TYPE, OBJECT, FILE, "100x100", identity)).thenReturn(stream);

    Response response = attachmentRest.getAttachment(null, request, TYPE, OBJECT, FILE, null, "100x100", false, "bytes=100-299", null);

    assertEquals(200, response.getStatus());
    assertSame(stream, response.getEntity());
    assertNull(header(response, "Accept-Ranges"));
  }

  @Test
  public void aRangeIsRefusedToWhoMayNotReadTheObject() throws Exception {
    when(attachmentService.getAttachment(TYPE, OBJECT, FILE, identity)).thenThrow(new IllegalAccessException());

    Response response = get("bytes=100-299", null);

    assertEquals(401, response.getStatus());
    assertNoCache(response);
    verify(attachmentService, never()).getAttachmentInputStream(any(), any(), any(), any(), any());
  }

  @Test
  public void theNotModifiedAnswerCarriesTheCacheRuleOfTheFile() throws Exception {
    when(request.evaluatePreconditions(new EntityTag(TAG))).thenAnswer(invocation -> Response.notModified());

    Response restricted = get(null, null);

    assertEquals(304, restricted.getStatus());
    assertTrue(cacheControl(restricted).isPrivate());
    assertTrue(cacheControl(restricted).isNoCache());
    assertEquals(-1, cacheControl(restricted).getMaxAge());

    when(attachmentService.isPublic(TYPE, OBJECT)).thenReturn(true);
    Response open = get(null, null);

    assertEquals(304, open.getStatus());
    assertFalse(cacheControl(open).isPrivate());
    verify(attachmentService, never()).getAttachmentInputStream(any(), any(), any(), any(), any());
  }

  @Test
  public void aFailedPreconditionOfAPublicFileIsNotCached() throws Exception {
    when(request.evaluatePreconditions(new EntityTag(TAG))).thenAnswer(invocation -> Response.status(412));
    lenient().when(attachmentService.isPublic(TYPE, OBJECT)).thenReturn(true);

    Response response = get(null, null);

    assertEquals(412, response.getStatus());
    assertNoCache(response);
    verify(attachmentService, never()).getAttachmentInputStream(any(), any(), any(), any(), any());
  }

  @Test
  public void aMissingObjectFileOrStoredContentIsNotFoundAndNotCached() throws Exception {
    when(attachmentService.getAttachment(TYPE, OBJECT, FILE, identity)).thenReturn(null);
    Response unknownFile = get(null, null);
    assertEquals(404, unknownFile.getStatus());
    assertNoCache(unknownFile);

    when(attachmentService.getAttachment(TYPE, OBJECT, FILE, identity)).thenThrow(new ObjectNotFoundException("gone"));
    Response unknownObject = get(null, null);
    assertEquals(404, unknownObject.getStatus());
    assertNoCache(unknownObject);
  }

  @Test
  public void aStoredContentThatIsGoneIsNotFoundRatherThanAnError() throws Exception {
    when(attachmentService.getAttachmentInputStream(TYPE, OBJECT, FILE, "0x0", identity)).thenThrow(new NoSuchFileException("gone"));

    Response response = get(null, null);

    assertEquals(404, response.getStatus());
    assertNoCache(response);
  }

  @Test
  public void aFileNotReadyIsToAskAgainInFiveSeconds() throws Exception {
    when(attachmentService.getAttachmentInputStream(TYPE, OBJECT, FILE, "0x0", identity)).thenThrow(new FileNotReadyException("copying"));

    Response response = get("bytes=0-99", null);

    assertEquals(503, response.getStatus());
    assertEquals("5", header(response, "Retry-After"));
    assertNoCache(response);
  }

  @Test
  public void aFileThatCannotBeReadIsAnErrorAndNotCached() throws Exception {
    when(attachmentService.getAttachmentInputStream(TYPE, OBJECT, FILE, "0x0", identity)).thenThrow(new IOException("disk"));

    Response response = get(null, null);

    assertEquals(500, response.getStatus());
    assertNoCache(response);
  }

  @Test
  public void aRequestWithNoObjectIsRefusedAndNotCached() {
    Response response = attachmentRest.getAttachment(null, request, TYPE, " ", FILE, null, "0x0", false, null, null);

    assertEquals(400, response.getStatus());
    assertNoCache(response);
  }

  private Response get(String range, String ifRange) {
    return attachmentRest.getAttachment(null, request, TYPE, OBJECT, FILE, null, "0x0", false, range, ifRange);
  }

  private static ObjectAttachmentDetail detail(String mimeType) {
    return new ObjectAttachmentDetail(FILE, "video.mp4", mimeType, CONTENT.length, UPDATED, "john");
  }

  private static String header(Response response, String name) {
    List<Object> values = response.getMetadata().get(name);
    return values == null || values.isEmpty() ? null : String.valueOf(values.get(0));
  }

  private static CacheControl cacheControl(Response response) {
    return (CacheControl) response.getMetadata().getFirst("Cache-Control");
  }

  private static void assertNoCache(Response response) {
    CacheControl cacheControl = cacheControl(response);
    assertTrue(cacheControl.isPrivate());
    assertTrue(cacheControl.isNoCache());
    assertEquals(-1, cacheControl.getMaxAge());
    assertFalse(cacheControl.isNoTransform());
  }

  private static byte[] body(Response response) throws IOException {
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    ((StreamingOutput) response.getEntity()).write(output);
    return output.toByteArray();
  }

  private static class CountingInputStream extends ByteArrayInputStream {

    private boolean closed;

    CountingInputStream(byte[] content) {
      super(content);
    }

    @Override
    public void close() throws IOException {
      closed = true;
      super.close();
    }

  }

}
