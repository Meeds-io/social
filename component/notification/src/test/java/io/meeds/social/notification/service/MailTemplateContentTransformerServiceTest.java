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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import org.exoplatform.commons.api.notification.service.template.TemplateContext;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.HTMLEntityEncoder;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.resources.ResourceBundleService;

import io.meeds.social.cms.model.ContentLink;
import io.meeds.social.cms.model.ContentLinkExtension;
import io.meeds.social.cms.model.ContentLinkIdentifier;
import io.meeds.social.cms.plugin.ContentLinkHtmlTransformerPlugin;
import io.meeds.social.cms.plugin.ContentLinkPlugin;
import io.meeds.social.cms.service.ContentLinkPluginService;
import io.meeds.social.cms.service.ContentLinkService;
import io.meeds.social.html.model.HtmlTransformerContext;
import io.meeds.social.html.utils.HtmlUtils;

/**
 * Pins what the social mail channel's content transformation does to a
 * context value and to a rendered mail: it resolves content links and relative
 * links, and it neither decodes nor encodes an entity, so that a value its
 * plugin or its template escaped once reaches the reader escaped once.
 * <p>
 * The rich text a mail quotes shows the title of an object it links to only
 * when the mail's recipient may view that object. The tests of the recipient
 * run the mail service and the content link transformer for real, over a
 * content link service that answers by reader: the one that reads the title
 * of any object for any reader answers a title for every object.
 */
public class MailTemplateContentTransformerServiceTest {

  private static final String                 DOMAIN        = "https://mail.test";

  private static final String                 NOTE_TYPE     = "notes";

  private static final String                 VISIBLE_ID    = "11";

  private static final String                 HIDDEN_ID     = "12";

  private static final String                 TITLE         = "Restructuring plan";

  private static final String                 RESTRICTED    = "(Access is restricted)";

  private static final String                 RECIPIENT_KEY = MailTemplateContentTransformerService.RECIPIENT_KEY;

  private static final String                 MAIL_TEXT     =
                                                        "<p>See <content-link contenteditable=\"false\" style=\"display: none;\">/notes:%s</content-link></p>";

  @Mock
  private ContentLinkService                  contentLinkService;

  @Mock
  private ContentLinkPluginService            contentLinkPluginService;

  @Mock
  private ContentLinkPlugin                   contentLinkPlugin;

  @Mock
  private ResourceBundleService               resourceBundleService;

  @Mock
  private PortalContainer                     portalContainer;

  @InjectMocks
  private ContentLinkHtmlTransformerPlugin    contentLinkHtmlTransformerPlugin;

  private AutoCloseable                       mocks;

  private MockedStatic<CommonsUtils>          commonsUtils;

  private MockedStatic<HtmlUtils>             htmlUtils;

  private TemplateContext                     ctx;

  private MailTemplateContentTransformerService service;

  @Before
  public void setUp() throws Exception {
    mocks = MockitoAnnotations.openMocks(this);
    commonsUtils = Mockito.mockStatic(CommonsUtils.class);
    commonsUtils.when(CommonsUtils::getCurrentDomain).thenReturn(DOMAIN);
    htmlUtils = Mockito.mockStatic(HtmlUtils.class);
    htmlUtils.when(() -> HtmlUtils.transform(anyString(), any(HtmlTransformerContext.class)))
             .thenAnswer(invocation -> invocation.getArgument(0));
    ctx = new TemplateContext("TestPlugin", "fr");
    service = new MailTemplateContentTransformerService(mock(CacheService.class));

    ContentLink visibleLink = new ContentLink(NOTE_TYPE, VISIBLE_ID, null, TITLE, "/portal/notes/" + VISIBLE_ID);
    visibleLink.setIcon("fa-file");
    ContentLink hiddenLink = new ContentLink(NOTE_TYPE, HIDDEN_ID, null, TITLE, "/portal/notes/" + HIDDEN_ID);
    hiddenLink.setIcon("fa-file");
    // The title of any object, for any reader
    lenient().when(contentLinkService.getLink(any(ContentLinkIdentifier.class)))
             .thenAnswer(invocation -> HIDDEN_ID.equals(invocation.<ContentLinkIdentifier> getArgument(0).getObjectId()) ? hiddenLink :
                                                                                                                         visibleLink);
    // john may view the first note, mary the none
    lenient().when(contentLinkService.getLink(argThat(link -> link != null && VISIBLE_ID.equals(link.getObjectId())),
                                              eq("john")))
             .thenReturn(visibleLink);
    lenient().when(contentLinkService.getLink(argThat(link -> link != null && HIDDEN_ID.equals(link.getObjectId())),
                                              eq("john")))
             .thenThrow(new IllegalAccessException("john can't view the note"));
    lenient().when(contentLinkService.getLink(any(ContentLinkIdentifier.class), eq("mary")))
             .thenThrow(new IllegalAccessException("mary can't view the note"));
    lenient().when(contentLinkService.getLink(any(ContentLinkIdentifier.class), eq("ghost")))
             .thenThrow(new ObjectNotFoundException("The note doesn't exist"));
    lenient().when(contentLinkPluginService.getPlugin(NOTE_TYPE)).thenReturn(contentLinkPlugin);
    lenient().when(contentLinkPlugin.getExtension()).thenReturn(new ContentLinkExtension(NOTE_TYPE, "notes", "fa-file", "note"));
  }

  @After
  public void tearDown() throws Exception {
    htmlUtils.close();
    commonsUtils.close();
    mocks.close();
  }

  /**
   * Runs the content links of the text through the real content link
   * transformer, over the content link service of {@link #setUp()}, which
   * answers by reader.
   */
  private void useTheContentLinkTransformer() {
    htmlUtils.when(() -> HtmlUtils.transform(anyString(), any(HtmlTransformerContext.class)))
             .thenAnswer(invocation -> contentLinkHtmlTransformerPlugin.transform(invocation.getArgument(0),
                                                                                  invocation.getArgument(1)));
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

  /**
   * A recipient who may view the linked object sees its title and its link.
   */
  @Test
  public void testRecipientWhoMayViewSeesTheTitle() {
    useTheContentLinkTransformer();
    String text = service.transform(String.format(MAIL_TEXT, VISIBLE_ID), context("john"));

    assertTrue(text, text.contains(TITLE));
    assertTrue(text, text.contains("/portal/notes/" + VISIBLE_ID));
    assertFalse(text, text.contains(RESTRICTED));
  }

  /**
   * A recipient who may not view the linked object sees the generic restricted
   * label, with neither its title nor its link.
   */
  @Test
  public void testRecipientWhoMayNotViewSeesNoTitle() {
    useTheContentLinkTransformer();
    String text = service.transform(String.format(MAIL_TEXT, HIDDEN_ID), context("john"));

    assertTrue(text, text.contains(RESTRICTED));
    assertFalse(text, text.contains(TITLE));
    assertFalse(text, text.contains("/portal/notes/"));
  }

  /**
   * Another recipient is checked on her own: the title of an object a first
   * recipient may view is not shown to one who may not.
   */
  @Test
  public void testTheTitleIsCheckedForEachRecipient() {
    useTheContentLinkTransformer();
    String forJohn = service.transform(String.format(MAIL_TEXT, VISIBLE_ID), context("john"));
    String forMary = service.transform(String.format(MAIL_TEXT, VISIBLE_ID), context("mary"));

    assertTrue(forJohn, forJohn.contains(TITLE));
    assertTrue(forMary, forMary.contains(RESTRICTED));
    assertFalse(forMary, forMary.contains(TITLE));
  }

  /**
   * A link to an object that does not exist is not told apart from a refused
   * one in a mail: neither shows a title.
   */
  @Test
  public void testRecipientSeesNoTitleOfAMissingObject() {
    useTheContentLinkTransformer();
    String text = service.transform(String.format(MAIL_TEXT, VISIBLE_ID), context("ghost"));

    assertFalse(text, text.contains(TITLE));
  }

  /**
   * A mail with no known recipient is transformed for no reader: the generic
   * restricted label shows, whatever the object, and no title is read.
   */
  @Test
  public void testNoRecipientSeesNoTitle() {
    useTheContentLinkTransformer();
    TemplateContext noRecipient = new TemplateContext("MyPlugin", "en");
    TemplateContext blankRecipient = context(" ");
    TemplateContext nullRecipient = context(null);

    for (TemplateContext context : new TemplateContext[] { noRecipient, blankRecipient, nullRecipient }) {
      for (String id : new String[] { VISIBLE_ID, HIDDEN_ID }) {
        String text = service.transform(String.format(MAIL_TEXT, id), context);

        assertTrue(text, text.contains(RESTRICTED));
        assertFalse(text, text.contains(TITLE));
        assertFalse(text, text.contains("/portal/notes/"));
      }
    }
    verify(contentLinkService, never()).getLink(any(ContentLinkIdentifier.class));
  }

  /**
   * The title read that has no reader is never used for a mail, whether its
   * recipient is known or not.
   */
  @Test
  public void testTitleOfAnyObjectIsNeverReadForAMail() {
    useTheContentLinkTransformer();
    service.transform(String.format(MAIL_TEXT, VISIBLE_ID), context("john"));
    service.transform(String.format(MAIL_TEXT, HIDDEN_ID), context("mary"));
    service.transform(String.format(MAIL_TEXT, HIDDEN_ID), new TemplateContext("MyPlugin", "en"));

    verify(contentLinkService, never()).getLink(any(ContentLinkIdentifier.class));
  }

  /**
   * The reader of the rich text is the recipient, with the language of the mail.
   */
  @Test
  public void testReaderIsTheRecipientInTheMailsLanguage() {
    List<HtmlTransformerContext> contexts = new ArrayList<>();
    htmlUtils.when(() -> HtmlUtils.transform(anyString(), any(HtmlTransformerContext.class))).thenAnswer(invocation -> {
      contexts.add(invocation.getArgument(1));
      return invocation.getArgument(0);
    });

    TemplateContext context = new TemplateContext("MyPlugin", "fr");
    context.put(RECIPIENT_KEY, "john");
    service.transform("<p>Hello</p>", context);
    service.transform("<p>Hello</p>", new TemplateContext("MyPlugin", "fr"));

    assertEquals(2, contexts.size());
    assertFalse(contexts.get(0).isSystem());
    assertEquals("john", contexts.get(0).getUsername());
    assertEquals("fr", contexts.get(0).getLocale().getLanguage());
    assertTrue(contexts.get(1).isSystem());
    assertNull(contexts.get(1).getUsername());
  }

  private TemplateContext context(String recipient) {
    TemplateContext context = new TemplateContext("MyPlugin", "en");
    context.put(RECIPIENT_KEY, recipient);
    return context;
  }

}
