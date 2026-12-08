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
package io.meeds.social.notification.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;

import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import org.exoplatform.commons.api.notification.service.template.TemplateContext;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.HTMLEntityEncoder;
import org.exoplatform.services.cache.CacheService;

import io.meeds.social.html.model.HtmlTransformerContext;
import io.meeds.social.html.utils.HtmlUtils;

/**
 * Pins what the social mail channel's content transformation does to a
 * context value and to a rendered mail: it resolves content links and relative
 * links, and it neither decodes nor encodes an entity, so that a value its
 * plugin or its template escaped once reaches the reader escaped once.
 */
public class MailTemplateContentTransformerServiceTest {

  private static final String         DOMAIN = "https://mail.test";

  private MockedStatic<CommonsUtils>  commonsUtils;

  private MockedStatic<HtmlUtils>     htmlUtils;

  private TemplateContext             ctx;

  private MailTemplateContentTransformerService service;

  @Before
  public void setUp() {
    commonsUtils = Mockito.mockStatic(CommonsUtils.class);
    commonsUtils.when(CommonsUtils::getCurrentDomain).thenReturn(DOMAIN);
    htmlUtils = Mockito.mockStatic(HtmlUtils.class);
    htmlUtils.when(() -> HtmlUtils.transform(anyString(), any(HtmlTransformerContext.class)))
             .thenAnswer(invocation -> invocation.getArgument(0));
    ctx = new TemplateContext("TestPlugin", "fr");
    service = new MailTemplateContentTransformerService(mock(CacheService.class));
  }

  @After
  public void tearDown() {
    htmlUtils.close();
    commonsUtils.close();
  }

  /**
   * An escaped value, a context value a plugin escaped or the mail a template
   * escaped, keeps every entity it carries: none is decoded into markup.
   */
  @Test
  public void testTransformKeepsTheEntitiesOfAnEscapedValue() {
    String escaped = "&lt;b&gt;bold&lt;/b&gt; &amp; &quot;quoted&quot; l&#39;apostrophe &lt;img src=&quot;x&quot;&gt;";

    assertEquals(escaped, service.transform(escaped, ctx));
  }

  /**
   * The value handed to the content links transformation is the one received,
   * not a decoded copy of it, and the transformation runs as the system in the
   * language of the mail.
   */
  @Test
  public void testTransformHandsTheValueUndecodedToTheContentLinksTransformation() {
    String escaped = "&lt;content-link&gt;/document/1&lt;/content-link&gt;";

    service.transform(escaped, ctx);

    ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
    ArgumentCaptor<HtmlTransformerContext> context = ArgumentCaptor.forClass(HtmlTransformerContext.class);
    htmlUtils.verify(() -> HtmlUtils.transform(html.capture(), context.capture()));
    assertEquals(escaped, html.getValue());
    assertTrue(context.getValue().isSystem());
    assertEquals(Locale.FRENCH, context.getValue().getLocale());
  }

  /**
   * A raw value is returned as it is: the transformation does not encode what
   * it does not decode, a template or a plugin escapes its own values.
   */
  @Test
  public void testTransformDoesNotEncodeARawValue() {
    String raw = "a < b > c \"d\" & e";

    assertEquals(raw, service.transform(raw, ctx));
  }

  /**
   * The markup the platform writes, and the content links it resolves, still
   * reach the reader: the result of the content links transformation is the one
   * returned.
   */
  @Test
  public void testTransformReturnsTheResolvedContentLinks() {
    String tag = "<content-link contenteditable=\"false\">/document/1</content-link>";
    String chip = "<a href=\"https://mail.test/d/1\" class=\"content-link\">The &lt;title&gt;</a>";
    htmlUtils.when(() -> HtmlUtils.transform(Mockito.eq("<p>" + tag + "</p>"), any(HtmlTransformerContext.class)))
             .thenReturn("<p>" + chip + "</p>");

    assertEquals("<p>" + chip + "</p>", service.transform("<p>" + tag + "</p>", ctx));
  }

  /**
   * A relative link of the resolved value is made absolute with the domain of
   * the platform, an absolute one and the surrounding markup are kept.
   */
  @Test
  public void testTransformMakesRelativeLinksAbsolute() {
    String html = "<table><tr><td><a href=\"/portal/s/space\">space</a> <a href=\"https://other.test/x\">x</a></td></tr></table>";

    assertEquals("<table><tr><td><a href=\"" + DOMAIN + "/portal/s/space\">space</a> <a href=\"https://other.test/x\">x</a></td></tr></table>",
                 service.transform(html, ctx));
  }

  /**
   * The relative URL a builder encoded with {@code HTMLEntityEncoder}, which
   * writes its slashes as entities, is made absolute as a raw one is: the link
   * of the mail still points to the platform once the mail client decodes the
   * attribute.
   */
  @Test
  public void testTransformMakesAnEncodedRelativeLinkAbsolute() {
    String encodedUrl = HTMLEntityEncoder.getInstance().encode("/portal/dw/profile/mary");
    assertTrue(encodedUrl, encodedUrl.startsWith("&#x2f;portal&#x2f;dw"));

    assertEquals("<a href=\"" + DOMAIN + "/portal&#x2f;dw&#x2f;profile&#x2f;mary\">Mary</a>",
                 service.transform("<a href=\"" + encodedUrl + "\">Mary</a>", ctx));
  }

  @Test
  public void testTransformMakesAnEncodedRelativeImageSourceAbsolute() {
    String encodedUrl = HTMLEntityEncoder.getInstance().encode("/portal/rest/avatar/mary");

    assertEquals("<img src=\"" + DOMAIN + "/portal&#x2f;rest&#x2f;avatar&#x2f;mary\" alt=\"Mary\"/>",
                 service.transform("<img src=\"" + encodedUrl + "\" alt=\"Mary\"/>", ctx));
  }

  /**
   * The encoded slash is recognised whatever the case of its {@code x} and of
   * its digits, and of the attribute name, which is kept as it was written.
   */
  @Test
  public void testTransformMakesAnEncodedRelativeLinkAbsoluteWhateverItsCase() {
    assertEquals("<a href=\"" + DOMAIN + "/x\">a</a>", service.transform("<a href=\"&#x2F;x\">a</a>", ctx));
    assertEquals("<a href=\"" + DOMAIN + "/x\">a</a>", service.transform("<a href=\"&#X2f;x\">a</a>", ctx));
    assertEquals("<a href=\"" + DOMAIN + "/x\">a</a>", service.transform("<a href=\"&#X2F;x\">a</a>", ctx));
    assertEquals("<a HREF=\"" + DOMAIN + "/x\">a</a>", service.transform("<a HREF=\"&#x2f;x\">a</a>", ctx));
  }

  /**
   * An encoded absolute URL is left as it is: its slashes are encoded as well,
   * but the value does not start with one.
   */
  @Test
  public void testTransformKeepsAnEncodedAbsoluteLink() {
    String encodedUrl = HTMLEntityEncoder.getInstance().encode("https://other.test/profile/mary");
    String html = "<a href=\"" + encodedUrl + "\">Mary</a><img src=\"" + encodedUrl + "\"/>";

    assertEquals(html, service.transform(html, ctx));
  }

  /**
   * An encoded slash that is not the first character of an {@code href} or
   * {@code src} value, or that is in another attribute or in the text, is not
   * the start of a relative link and is left as it is.
   */
  @Test
  public void testTransformKeepsAnEncodedSlashThatDoesNotStartTheValue() {
    String html = "<a href=\"page&#x2f;one\">a</a><a href=\" &#x2f;two\">b</a><img src=\"x&#x2f;y.png\"/>"
                  + "<span title=\"&#x2f;three\">&#x2f;four</span><a data=\"href=&#x2f;five\">c</a>";

    assertEquals(html, service.transform(html, ctx));
  }

  @Test
  public void testTransformOfANullValueIsNull() {
    assertNull(service.transform(null, ctx));
  }

}
