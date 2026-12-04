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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.util.Arrays;

import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.MultivaluedMap;

import org.exoplatform.services.rest.impl.ContainerResponse;
import org.exoplatform.services.rest.impl.MultivaluedMapImpl;
import org.exoplatform.services.rest.tools.ByteArrayContainerResponseWriter;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.ObjectAttachmentDetail;
import org.exoplatform.social.service.rest.api.VersionResources;
import org.exoplatform.social.service.test.AbstractResourceTest;

/**
 * Sends the attachment requests through the REST engine, so the Range and
 * If-Range headers are bound by their names and the preconditions are
 * evaluated by the engine, as a browser seeking in a video reaches them.
 */
public class AttachmentRestEngineTest extends AbstractResourceTest {

  private static final String TYPE    = "contentBlock";

  private static final String OBJECT  = "block";

  private static final String FILE    = "5";

  private static final long   UPDATED = 1234L;

  private static final String TAG     = Long.valueOf(UPDATED).hashCode() + "-0x0";

  private static final String URL     = "/" + VersionResources.VERSION_ONE + "/social/attachments/" + TYPE + "/" + OBJECT + "/"
      + FILE;

  private static final byte[] CONTENT = new byte[1000];

  private AttachmentService   attachmentService;

  @Override
  public void setUp() throws Exception {
    super.setUp();
    for (int i = 0; i < CONTENT.length; i++) {
      CONTENT[i] = (byte) i;
    }
    attachmentService = mock(AttachmentService.class);
    when(attachmentService.getAttachment(eq(TYPE), eq(OBJECT), eq(FILE), any()))
      .thenReturn(new ObjectAttachmentDetail(FILE, "video.mp4", "video/mp4", CONTENT.length, UPDATED, "john"));
    when(attachmentService.getAttachmentInputStream(eq(TYPE), eq(OBJECT), eq(FILE), eq("0x0"), any()))
      .thenAnswer(invocation -> new ByteArrayInputStream(CONTENT));
    addResource(new AttachmentRest(attachmentService), null);
    startSessionAs("john");
  }

  @Override
  public void tearDown() throws Exception {
    removeResource(AttachmentRest.class);
    super.tearDown();
  }

  public void testARangeHeaderIsAnsweredWithThePartAskedThroughTheEngine() throws Exception {
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Range", "bytes=100-199");
    ByteArrayContainerResponseWriter writer = new ByteArrayContainerResponseWriter();

    ContainerResponse response = service("GET", URL, "", headers, null, null, writer);

    assertEquals(206, response.getStatus());
    assertEquals("bytes 100-199/1000", String.valueOf(writer.getHeaders().getFirst("Content-Range")));
    assertEquals("100", String.valueOf(writer.getHeaders().getFirst("Content-Length")));
    assertEquals("bytes", String.valueOf(writer.getHeaders().getFirst("Accept-Ranges")));
    assertTrue(Arrays.equals(Arrays.copyOfRange(CONTENT, 100, 200), writer.getBody()));
  }

  public void testARangeForAnotherTagIsAnsweredWithTheWholeFileThroughTheEngine() throws Exception {
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Range", "bytes=100-199");
    headers.putSingle("If-Range", "\"other\"");
    ByteArrayContainerResponseWriter writer = new ByteArrayContainerResponseWriter();

    ContainerResponse response = service("GET", URL, "", headers, null, null, writer);

    assertEquals(200, response.getStatus());
    assertNull(writer.getHeaders().getFirst("Content-Range"));
    assertTrue(Arrays.equals(CONTENT, writer.getBody()));
  }

  public void testTheTagAnsweredMakesTheEngineAnswerNotModified() throws Exception {
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("If-None-Match", "\"" + TAG + "\"");
    ByteArrayContainerResponseWriter writer = new ByteArrayContainerResponseWriter();

    ContainerResponse response = service("GET", URL, "", headers, null, null, writer);

    assertEquals(304, response.getStatus());
    assertEquals(0, writer.getBody() == null ? 0 : writer.getBody().length);
    CacheControl cacheControl = (CacheControl) writer.getHeaders().getFirst("Cache-Control");
    assertTrue(cacheControl.isPrivate());
    assertTrue(cacheControl.isNoCache());
    assertEquals(-1, cacheControl.getMaxAge());
  }

  public void testAFailedIfMatchIsAnsweredByTheEngineWithoutCaching() throws Exception {
    when(attachmentService.isPublic(TYPE, OBJECT)).thenReturn(true);
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("If-Match", "\"other\"");
    ByteArrayContainerResponseWriter writer = new ByteArrayContainerResponseWriter();

    ContainerResponse response = service("GET", URL, "", headers, null, null, writer);

    assertEquals(412, response.getStatus());
    CacheControl cacheControl = (CacheControl) writer.getHeaders().getFirst("Cache-Control");
    assertTrue(cacheControl.isPrivate());
    assertTrue(cacheControl.isNoCache());
    assertEquals(-1, cacheControl.getMaxAge());
  }

}
