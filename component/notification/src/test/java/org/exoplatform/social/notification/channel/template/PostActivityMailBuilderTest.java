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
package org.exoplatform.social.notification.channel.template;

import java.util.List;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.channel.AbstractChannel;
import org.exoplatform.commons.api.notification.channel.ChannelManager;
import org.exoplatform.commons.api.notification.channel.template.AbstractTemplateBuilder;
import org.exoplatform.commons.api.notification.model.ChannelKey;
import org.exoplatform.commons.api.notification.model.MessageInfo;
import org.exoplatform.commons.api.notification.model.NotificationInfo;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.api.notification.plugin.BaseNotificationPlugin;
import org.exoplatform.commons.api.notification.service.template.TemplateContext;
import org.exoplatform.commons.notification.channel.MailChannel;
import org.exoplatform.commons.notification.impl.NotificationContextImpl;
import org.exoplatform.commons.notification.template.TemplateUtils;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.HTMLEntityEncoder;
import org.exoplatform.social.notification.AbstractPluginTest;
import org.exoplatform.social.notification.plugin.PostActivityPlugin;

public class PostActivityMailBuilderTest extends AbstractPluginTest {
  private ChannelManager manager;
  
  @Override
  public void setUp() throws Exception {
    super.setUp();
    manager = getService(ChannelManager.class);
  }
  
  @Override
  public void tearDown() throws Exception {
    super.tearDown();
  }
  

  @Override
  public AbstractTemplateBuilder getTemplateBuilder() {
    AbstractChannel channel = manager.getChannel(ChannelKey.key(MailChannel.ID));
    assertTrue(channel != null);
    assertTrue(channel.hasTemplateBuilder(PluginKey.key(PostActivityPlugin.ID)));
    return channel.getTemplateBuilder(PluginKey.key(PostActivityPlugin.ID));
  }
  
  @Override
  public BaseNotificationPlugin getPlugin() {
    return pluginService.getPlugin(PluginKey.key(PostActivityPlugin.ID));
  }
  
  public void testSimpleCase() throws Exception {
    //STEP 1 post activity
    makeActivity(demoIdentity, "demo post activity on activity stream of root");
    
    List<NotificationInfo> list = assertMadeMailDigestNotifications(rootIdentity.getRemoteId(), 1);
    NotificationInfo postActivityNotification = list.get(0);
    
    //STEP 2 assert Message info
    NotificationContext ctx = NotificationContextImpl.cloneInstance();
    ctx.setNotificationInfo(postActivityNotification.setTo("root"));
    MessageInfo info = buildMessageInfo(ctx);
    
    assertSubject(info, getFullName("demo") + " posted on your activity stream");
    assertBody(info, "New post on your activity stream");
    assertBody(info, "demo post activity on activity stream of root");
  }

  /**
   * A value a plugin escaped before putting it in the context, which the
   * template writes as it is, reaches the mail escaped once: neither
   * {@code processSubject}, which visits every value of the context, nor
   * {@code processGroovy}, which transforms the rendered mail, decodes it, and
   * it is not escaped a second time. The rendered mail is still transformed: its
   * relative links are made absolute.
   */
  public void testEscapedContextValueReachesTheMailEscapedOnce() {
    TemplateContext templateContext = new TemplateContext(PostActivityPlugin.ID, "en");
    templateContext.put("FIRSTNAME", "&lt;b&gt;Mary&lt;/b&gt; &amp; &lt;img src=&quot;x&quot;&gt;");
    templateContext.put("USER", "demo");
    templateContext.put("PROFILE_URL", "https://mail.test/profile");
    templateContext.put("ACTIVITY", "an activity");
    templateContext.put("OPEN_URL", "/portal/open");
    templateContext.put("REPLY_ACTION_URL", "https://mail.test/reply");
    templateContext.put("VIEW_FULL_DISCUSSION_ACTION_URL", "https://mail.test/view");
    templateContext.put("FOOTER_LINK", "https://mail.test/settings");

    TemplateUtils.processSubject(templateContext);
    String body = TemplateUtils.processGroovy(templateContext);

    assertTrue(body, body.contains("href=\"" + CommonsUtils.getCurrentDomain() + "/portal/open\""));
    assertTrue(body, body.contains("Hi &lt;b&gt;Mary&lt;/b&gt; &amp; &lt;img src=&quot;x&quot;&gt;,"));
    assertFalse(body, body.contains("<b>Mary</b>"));
    assertFalse(body, body.contains("<img src=\"x\">"));
    assertFalse(body, body.contains("&amp;lt;"));
    assertFalse(body, body.contains("&amp;amp;"));
  }

  /**
   * A relative profile URL that a builder encodes with {@code HTMLEntityEncoder}
   * before putting it in the context, as the processes and the documents
   * builders do, and that the template prints in an {@code href} as it is, is
   * made absolute in the mail: the link still points to the platform once the
   * mail client decodes the attribute.
   */
  public void testEncodedRelativeProfileLinkReachesTheMailAbsolute() throws Exception {
    TemplateContext templateContext = new TemplateContext(PostActivityPlugin.ID, "en");
    templateContext.put("FIRSTNAME", "Mary");
    templateContext.put("USER", "demo");
    templateContext.put("PROFILE_URL", HTMLEntityEncoder.getInstance().encode("/portal/dw/profile/demo"));
    templateContext.put("ACTIVITY", "an activity");
    templateContext.put("OPEN_URL", "https://mail.test/open");
    templateContext.put("REPLY_ACTION_URL", "https://mail.test/reply");
    templateContext.put("VIEW_FULL_DISCUSSION_ACTION_URL", "https://mail.test/view");
    templateContext.put("FOOTER_LINK", "https://mail.test/settings");

    TemplateUtils.processSubject(templateContext);
    String body = TemplateUtils.processGroovy(templateContext);

    Element profileLink = Jsoup.parse(body).selectFirst("strong > a");
    assertNotNull(body, profileLink);
    assertEquals("demo", profileLink.text());
    assertEquals(CommonsUtils.getCurrentDomain() + "/portal/dw/profile/demo", profileLink.attr("href"));
    assertFalse(body, body.contains("href=\"&#x2f;"));
  }
  
}
