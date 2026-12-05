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
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.notification.AbstractPluginTest;
import org.exoplatform.social.notification.plugin.LikeCommentPlugin;

public class LikeCommentMailBuilderTest extends AbstractPluginTest {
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
    assertNotNull(channel);
    assertTrue(channel.hasTemplateBuilder(PluginKey.key(LikeCommentPlugin.ID)));
    return channel.getTemplateBuilder(PluginKey.key(LikeCommentPlugin.ID));
  }
  
  @Override
  public BaseNotificationPlugin getPlugin() {
    return pluginService.getPlugin(PluginKey.key(LikeCommentPlugin.ID));
  }
  
  public void testSimpleCase() throws Exception {
    //STEP 1 post activity and comment it
    ExoSocialActivity activity = makeActivity(rootIdentity, "root post an activity");
    ExoSocialActivity comment = makeComment(activity, rootIdentity, getName());

    //STEP 2 like activity
    activityManager.saveLike(comment, demoIdentity);

    assertMadeMailDigestNotifications(1);
    List<NotificationInfo> list = assertMadeMailDigestNotifications(rootIdentity.getRemoteId(), 1);
    NotificationInfo likeNotification = list.get(0);
    
    //STEP 3 assert Message info
    NotificationContext ctx = NotificationContextImpl.cloneInstance();
    ctx.setNotificationInfo(likeNotification.setTo("root"));
    MessageInfo info = buildMessageInfo(ctx);
    
    assertSubject(info, getFullName("demo") + " likes your comment testSimpleCase");
    assertBody(info, "New like on your activity stream");
  }
  

  /**
   * A raw value a plugin puts in the context, which the template escapes when
   * it writes it ({@code _ctx.escapeHTML}), reaches the mail escaped once: the
   * mail is not decoded after the template rendered it.
   */
  public void testTemplateEscapeOfARawContextValueReachesTheMail() {
    TemplateContext templateContext = new TemplateContext(LikeCommentPlugin.ID, "en");
    templateContext.put("FIRSTNAME", "<b>Mary</b> & \"Jane\"");
    templateContext.put("USER", "<i>demo</i>");
    templateContext.put("PROFILE_URL", "https://mail.test/profile");
    templateContext.put("ACTIVITY", "an activity");
    templateContext.put("OPEN_URL", "https://mail.test/open");
    templateContext.put("REPLY_ACTION_URL", "https://mail.test/reply");
    templateContext.put("VIEW_FULL_DISCUSSION_ACTION_URL", "https://mail.test/view");
    templateContext.put("FOOTER_LINK", "https://mail.test/settings");

    TemplateUtils.processSubject(templateContext);
    String body = TemplateUtils.processGroovy(templateContext);

    assertTrue(body, body.contains("Hi &lt;b&gt;Mary&lt;/b&gt; &amp; &quot;Jane&quot;,"));
    assertTrue(body, body.contains("&lt;i&gt;demo&lt;/i&gt;"));
    assertFalse(body, body.contains("<b>Mary</b>"));
    assertFalse(body, body.contains("<i>demo</i>"));
    assertFalse(body, body.contains("&amp;lt;"));
  }

}
