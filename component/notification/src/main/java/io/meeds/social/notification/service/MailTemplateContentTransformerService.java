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
package io.meeds.social.notification.service;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.LocaleUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.api.notification.service.template.TemplateContext;
import org.exoplatform.commons.notification.template.TemplateContentTransformerService;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.security.Identity;

import io.meeds.social.html.model.HtmlTransformerContext;
import io.meeds.social.html.utils.HtmlUtils;

/**
 * Renders the mails and their context for the social mail channel. A value a
 * plugin puts in the context, and the mail a template writes, keep the HTML
 * escapes they carry: the transformation resolves the content links and the
 * relative links, and never decodes an entity, so that a value escaped once by
 * its plugin or by its template reaches the reader escaped once.
 */
@Service
public class MailTemplateContentTransformerService extends TemplateContentTransformerService {

  /**
   * The key of the {@link TemplateContext} entry holding the username of the
   * recipient of the notification the template renders. The content links the
   * rich text of the rendered notification holds directly are resolved for
   * that reader: an object it links to shows its title only when the recipient
   * may view it. A template rendered without it is transformed for no reader,
   * which reveals nothing of the objects it links to.
   */
  public static final String   RECIPIENT_KEY                      = "RECIPIENT";

  private static final String  RELATIVE_PATH_LINK_PATTERN         = "href=\"/";

  private static final String  RELATIVE_PATH_LINK_REPLACEMENT     = "href=\"%s/";

  /**
   * An {@code href} or a {@code src} whose value starts with a slash that
   * {@code HTMLEntityEncoder} has encoded: the add-ons encode the URLs they put
   * in the context with it, and it writes a slash as {@code &#x2f;}. Only the
   * attribute value's first character counts, and the hexadecimal digits and
   * the {@code x} are matched whatever their case.
   */
  private static final String  ENCODED_RELATIVE_PATH_LINK_REPLACEMENT = "$1=\"%s/";

  private static final Pattern ENCODED_RELATIVE_PATH_LINK_PATTERN = Pattern.compile("(href|src)=\"&#x2f;",
                                                                                    Pattern.CASE_INSENSITIVE);

  private String               relativePathLinkReplacement;

  private final String         encodedRelativePathLinkReplacement;

  public MailTemplateContentTransformerService(CacheService cacheService) {
    super(cacheService);
    String domain = CommonsUtils.getCurrentDomain();
    this.relativePathLinkReplacement = String.format(RELATIVE_PATH_LINK_REPLACEMENT, domain);
    this.encodedRelativePathLinkReplacement = String.format(ENCODED_RELATIVE_PATH_LINK_REPLACEMENT, Matcher.quoteReplacement(domain));
  }

  @Override
  public String processGroovy(TemplateContext ctx) {
    String html = super.processGroovy(ctx);
    return transform(html, ctx);
  }

  /**
   * Resolves the content links of a context value or of a rendered mail and
   * makes its relative links absolute, those whose leading slash an
   * {@code HTMLEntityEncoder} encoded included, so that the link a builder
   * encoded still points to the platform. The value is not decoded: its
   * entities stay as they were written, and a mail client decodes an
   * attribute value. The subject decodes only part of what it renders
   * ({@code TemplateContentTransformerService#processSubject}): the value of
   * {@code SUBJECT} when a builder sets it, else the whole rendered subject
   * line; when {@code SUBJECT} is set, the other values the subject line
   * names keep the entities the builder wrote.
   *
   * @param value a context value or a rendered mail
   * @param ctx the template context, which gives the language and the recipient
   * @return the transformed value, null for a null value
   */
  @Override
  protected String transform(String value, TemplateContext ctx) {
    if (value == null) {
      return null;
    }
    Locale locale = LocaleUtils.toLocale(ctx.getLanguage());
    value = HtmlUtils.transform(value, getHtmlTransformerContext(ctx, locale));
    if (value.contains(RELATIVE_PATH_LINK_PATTERN)) {
      value = value.replace(RELATIVE_PATH_LINK_PATTERN, relativePathLinkReplacement);
    }
    value = ENCODED_RELATIVE_PATH_LINK_PATTERN.matcher(value).replaceAll(encodedRelativePathLinkReplacement);
    return value;
  }

  /**
   * The reader of a rendered notification is its recipient, when the context
   * names one, else nobody.
   *
   * @param ctx the template context of the notification
   * @param locale the recipient's locale
   * @return the HTML transformation context of the notification's rich text
   */
  private HtmlTransformerContext getHtmlTransformerContext(TemplateContext ctx, Locale locale) {
    String recipient = ctx.get(RECIPIENT_KEY) instanceof String username ? username : null;
    return StringUtils.isBlank(recipient) ? new HtmlTransformerContext(true, locale) :
                                          new HtmlTransformerContext(new Identity(recipient), locale);
  }

}
