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
package org.exoplatform.social.core.utils;

import static org.exoplatform.social.core.BaseActivityProcessorPlugin.TEMPLATE_PARAM_LIST_DELIM;
import static org.exoplatform.social.core.BaseActivityProcessorPlugin.TEMPLATE_PARAM_TO_PROCESS;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.collections.MapUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.apache.commons.text.StringEscapeUtils;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.service.LinkProvider;

public class MentionUtils {

  private static final String    DEFAULT_TITLE_TEMPLATE_PARAM = "default_title";

  private static final String    COMMENT_TEMPLATE_PARAM       = "comment";

  private static final Log       LOG                          = ExoLogger.getLogger(MentionUtils.class);

  private static final Pattern   USER_MENTION_PATTERN         = Pattern.compile("@((?![\\s<>/%'\"=])[\\p{ASCII}])+([<\\s]|$)");

  private static final Pattern   ROLE_MENTION_PATTERN         =
                                                      Pattern.compile("@((?![\\s<>/%'\"=])[\\p{ASCII}])+:(\\d+)([<\\s]|$)");

  private static final int       ROLE_MENTION_IDENTITY_ID_GROUP = 2;

  private static final String    MENTION_LINK_CLASS           = "user-suggester";

  private static final String    LINK_END                     = "</a>";

  /** The opening tag of a link, its attributes in group 1 */
  private static final Pattern   LINK_PATTERN                 =
                                              Pattern.compile("<a\\b((?:[^<>\"']++|\"[^\"]*+\"|'[^']*+'){0,100}+)>",
                                                              Pattern.CASE_INSENSITIVE);

  /** A text the sanitizer wrote with an encoded @, up to a whitespace or a tag */
  private static final Pattern   ENCODED_MENTION_PATTERN      = Pattern.compile("&#64;([^<\\s]++)");

  /** An attribute of a tag: its name, then its value in group 2 or 3 */
  private static final Pattern   ATTRIBUTE_PATTERN            =
                                                   Pattern.compile("(?<![\\w:-])([\\w:-]++)\\s*+=\\s*+(?:\"([^\"]*+)\"|'([^']*+)')");

  /** The address of a user's profile, the username in group 1 */
  private static final Pattern   PROFILE_PATTERN              = Pattern.compile("/profile/([^/?#\\s]++)/?(?:[?#].*)?$");

  private static IdentityManager identityManager;

  private MentionUtils() {
    // Static methods, thus no need to constructor
  }

  /**
   * Gives the usernames mentioned as {@code @username} in a message, a mention
   * ending on a whitespace, the end of the text or the {@code <} of a tag, and
   * keeps only the enabled, non-deleted users.
   *
   * @param message the message text or HTML
   * @return the mentioned usernames, empty when none
   */
  public static Set<String> getMentionedUsernames(String message) {
    if (message == null || message.trim().isEmpty()) {
      return Collections.emptySet();
    }

    Set<String> usernames = new HashSet<>();
    Matcher matcher = USER_MENTION_PATTERN.matcher(message);
    while (matcher.find()) {
      String username = mentionText(matcher);
      if (StringUtils.isBlank(username)
          || !isUserEnabled(username)) {
        continue;
      }
      usernames.add(username);
    }
    return usernames;
  }

  /**
   * Gives the space roles mentioned as {@code @role:spaceIdentityId} in a
   * message for the given space, a mention ending on a whitespace, the end of
   * the text or the {@code <} of a tag.
   *
   * @param message the message text or HTML
   * @param identityId the identity id of the space whose role mentions are kept
   * @return the mentioned roles, empty when none
   */
  public static Set<String> getMentionedRoles(String message, String identityId) {
    if (message == null || message.trim().isEmpty()) {
      return Collections.emptySet();
    }

    Set<String> roles = new HashSet<>();
    Matcher matcher = ROLE_MENTION_PATTERN.matcher(message);
    while (matcher.find()) {
      String role = mentionedRole(matcher);
      String groupIdentityId = matcher.group(ROLE_MENTION_IDENTITY_ID_GROUP);
      if (StringUtils.isBlank(role)
          || NumberUtils.toLong(groupIdentityId) == 0
          || !StringUtils.equals(identityId, groupIdentityId)) {
        continue;
      }
      roles.add(role);
    }
    return roles;
  }

  public static String substituteUsernames(String message) {
    return substituteUsernames(getIdentityManager(), null, message, null);
  }

  public static String substituteUsernames(String message, Locale locale) {
    return substituteUsernames(getIdentityManager(), null, message, locale);
  }

  public static String substituteUsernames(String portalOwner, String message) {
    return substituteUsernames(getIdentityManager(), portalOwner, message, null);
  }

  public static String substituteUsernames(String portalOwner, String message, Locale locale) {
    return substituteUsernames(getIdentityManager(), portalOwner, message, locale);
  }

  public static void substituteUsernames(ExoSocialActivity activity, String portalOwner) {
    substituteUsernames(activity, getTemplateParamKeysToFilter(activity), portalOwner);
  }

  public static void substituteUsernames(ExoSocialActivity activity, List<String> templateParamKeys, String portalOwner) {
    activity.setTitle(substituteUsernames(portalOwner, activity.getTitle()));
    activity.setBody(substituteUsernames(portalOwner, activity.getBody()));
    Map<String, String> templateParams = activity.getTemplateParams();
    if (MapUtils.isNotEmpty(templateParams)) {
      for (String key : templateParamKeys) {
        templateParams.put(key, substituteUsernames(portalOwner, templateParams.get(key)));
      }
      templateParams.computeIfPresent(COMMENT_TEMPLATE_PARAM, (key, value) -> substituteUsernames(portalOwner, value));
      templateParams.computeIfPresent(DEFAULT_TITLE_TEMPLATE_PARAM, (key, value) -> substituteUsernames(portalOwner, value));
    }
  }

  public static String substituteUsernames(IdentityManager identityManager, String portalOwner, String message) {
    return substituteUsernames(identityManager, portalOwner, message, null);
  }

  /**
   * Replaces every {@code @username} mention of an enabled user by the user's
   * profile link, then every role mention by its role link (see
   * {@link #substituteRoles(IdentityManager, String, Locale)}). The link is
   * followed by the {@code <} of the tag the mention preceded, or by a single
   * space.
   *
   * @param identityManager the service resolving the mentioned identities
   * @param portalOwner the portal owner used to build the profile URLs
   * @param message the message text or HTML
   * @param locale the locale of the role labels
   * @return the message with its mentions substituted
   */
  public static String substituteUsernames(IdentityManager identityManager, String portalOwner, String message, Locale locale) {
    if (message == null || message.trim().isEmpty()) {
      return message;
    }
    Matcher matcher = USER_MENTION_PATTERN.matcher(message);
    StringBuffer buf = new StringBuffer();
    while (matcher.find()) {
      String username = mentionText(matcher);
      if (StringUtils.isBlank(username)) {
        continue;
      }
      appendUsernameReplacement(identityManager, matcher, buf, username, portalOwner);
    }
    if (buf.length() > 0) {
      matcher.appendTail(buf);
      message = buf.toString().trim();
    }
    return substituteRoles(identityManager, message, locale);
  }

  /**
   * Replaces every {@code @role:spaceIdentityId} mention of an enabled space by
   * the space role link, followed by the {@code <} of the tag the mention
   * preceded, or by a single space.
   *
   * @param identityManager the service resolving the space identities
   * @param message the message text or HTML
   * @param locale the locale of the role labels
   * @return the message with its role mentions substituted
   */
  public static String substituteRoles(IdentityManager identityManager, String message, Locale locale) {
    if (StringUtils.isBlank(message)) {
      return message;
    }
    Matcher matcher = ROLE_MENTION_PATTERN.matcher(message);
    String identityId = null;
    StringBuffer buf = new StringBuffer();
    while (matcher.find()) {
      String role = mentionedRole(matcher);
      identityId = matcher.group(ROLE_MENTION_IDENTITY_ID_GROUP);
      long spaceIdentityId = NumberUtils.toLong(identityId);
      if (StringUtils.isBlank(role)
          || spaceIdentityId == 0
          || !isIdentityEnabled(identityManager.getIdentity(spaceIdentityId))) {
        continue;
      }
      appendRoleReplacement(matcher, buf, role, identityId, locale);
    }
    if (buf.length() > 0) {
      matcher.appendTail(buf);
      message = buf.toString().trim();
    }
    return message;
  }

  /**
   * Turns the links written by {@link #substituteUsernames(String)} back into
   * the mentions they display, for a text that was read with its links and is
   * saved again. Only the users and the roles the stored text mentions are
   * turned back: any other link stays a link, since turning it into a mention
   * would notify someone nobody mentioned. A stored mention that names nobody
   * to link, as a disabled user, is read with its {@code @} encoded by the
   * sanitizer: it is turned back too.
   *
   * @param message the text to save, may be null
   * @param storedMessage the text as it is stored, with its mentions, may be
   *          null
   * @return the text to save with the stored mentions in place of their links
   */
  public static String restoreMentions(String message, String storedMessage) {
    if (StringUtils.isBlank(message) || StringUtils.isBlank(storedMessage)) {
      return message;
    }
    Map<String, String> storedMentions = getMentionTexts(storedMessage);
    if (storedMentions.isEmpty()) {
      return message;
    }
    message = decodeMentions(message, storedMentions);
    StringBuilder text = new StringBuilder();
    Matcher link = LINK_PATTERN.matcher(message);
    int copied = 0;
    int from = 0;
    while (link.find(from)) {
      from = link.end();
      int linkEnd = message.indexOf(LINK_END, link.end());
      if (linkEnd < 0) {
        break;
      }
      String linkedMention = getLinkedMention(link.group(1));
      String mention = linkedMention == null ? null : storedMentions.get(linkedMention.toLowerCase(Locale.ROOT));
      if (mention != null) {
        text.append(message, copied, link.start());
        if (endsWithMention(text)) {
          // two mentions side by side would be read as a single name
          text.append(' ');
        }
        text.append('@').append(mention);
        copied = linkEnd + LINK_END.length();
        from = copied;
        // any character but a whitespace or a tag would be read as part of the
        // name
        if (copied < message.length() && message.charAt(copied) != '<' && !isMentionSpace(message.charAt(copied))) {
          text.append(' ');
        }
      }
    }
    return text.append(message, copied, message.length()).toString();
  }

  /**
   * Gives the mentions of a text, of users as {@code username} and of roles as
   * {@code role:spaceIdentityId}, whether they name someone or not.
   *
   * @param message the message text or HTML, may be null
   * @return the mentions as they are written, by their lower case form
   */
  public static Map<String, String> getMentionTexts(String message) {
    Map<String, String> mentions = new HashMap<>();
    if (StringUtils.isBlank(message)) {
      return mentions;
    }
    Matcher matcher = USER_MENTION_PATTERN.matcher(message);
    while (matcher.find()) {
      String mention = mentionText(matcher);
      mentions.putIfAbsent(mention.toLowerCase(Locale.ROOT), mention);
    }
    return mentions;
  }

  public static void substituteRoleWithLocale(ExoSocialActivity activity, Locale locale) {
    activity.setTitle(substituteRoleWithLocale(activity.getTitle(), locale));
    activity.setBody(substituteRoleWithLocale(activity.getBody(), locale));
    Map<String, String> templateParams = activity.getTemplateParams();
    if (MapUtils.isNotEmpty(templateParams)) {
      templateParams.computeIfPresent(COMMENT_TEMPLATE_PARAM, (key, value) -> substituteRoleWithLocale(value, locale));
      templateParams.computeIfPresent(DEFAULT_TITLE_TEMPLATE_PARAM, (key, value) -> substituteRoleWithLocale(value, locale));

      List<String> templateParamKeys = getTemplateParamKeysToFilter(activity);
      if (MapUtils.isNotEmpty(templateParams)) {
        for (String key : templateParamKeys) {
          templateParams.computeIfPresent(key, (mapKey, value) -> substituteRoleWithLocale(value, locale));
        }
      }
    }
  }

  public static String substituteRoleWithLocale(String message, Locale locale) {
    if (StringUtils.isNotBlank(message)
        && locale != null
        && !LinkProvider.getDefaultLocale().equals(locale)) {
      Locale defaultLocale = LinkProvider.getDefaultLocale();
      message = message.replace(LinkProvider.getGroupRoleLabel("member", defaultLocale),
                                LinkProvider.getGroupRoleLabel("member", locale));
      message = message.replace(LinkProvider.getGroupRoleLabel("manager", defaultLocale),
                                LinkProvider.getGroupRoleLabel("manager", locale));
      message = message.replace(LinkProvider.getGroupRoleLabel("redactor", defaultLocale),
                                LinkProvider.getGroupRoleLabel("redactor", locale));
      message = message.replace(LinkProvider.getGroupRoleLabel("publisher", defaultLocale),
                                LinkProvider.getGroupRoleLabel("publisher", locale));
    }
    return message;
  }

  /**
   * Replaces the current user mention match with the user's profile link,
   * followed by the delimiter the mention pattern consumed (see
   * {@link #mentionDelimiter(Matcher)}). Leaves the mention as plain text when
   * the user is unknown, deleted or disabled.
   *
   * @param identityManager the service resolving the mentioned user's identity
   * @param matcher the matcher positioned on a {@code USER_MENTION_PATTERN}
   *          match
   * @param buf the buffer receiving the substituted text
   * @param username the mentioned username, without its {@code @} and its
   *          delimiter
   * @param portalOwner the portal owner used to build the profile URL
   */
  private static void appendUsernameReplacement(IdentityManager identityManager,
                                                Matcher matcher,
                                                StringBuffer buf,
                                                String username,
                                                String portalOwner) {
    try {
      Identity identity = identityManager.getOrCreateUserIdentity(username);
      if (identity == null || identity.isDeleted() || !identity.isEnable()) {
        return;
      }
      String profileLink = LinkProvider.getProfileLink(username, portalOwner);
      // Insert replacement
      if (StringUtils.isNotBlank(profileLink)) {
        // the link is literal text, not a replacement template: its $ and backslashes stay as they are
        matcher.appendReplacement(buf, Matcher.quoteReplacement(profileLink + mentionDelimiter(matcher)));
      }
    } catch (Exception e) {
      LOG.warn("Error while retrieving link for profile of user {}", username, e);
    }
  }

  /**
   * Replaces the current role mention match with the space role link, followed
   * by the delimiter the mention pattern consumed (see
   * {@link #mentionDelimiter(Matcher)}).
   *
   * @param matcher the matcher positioned on a {@code ROLE_MENTION_PATTERN}
   *          match
   * @param buf the buffer receiving the substituted text
   * @param role the mentioned role, without its {@code @}, its space identity id
   *          and its delimiter
   * @param identityId the identity id of the space whose role is mentioned
   * @param locale the locale of the role label
   */
  private static void appendRoleReplacement(Matcher matcher,
                                            StringBuffer buf,
                                            String role,
                                            String identityId,
                                            Locale locale) {
    try {
      String roleLink = LinkProvider.getGroupRoleLink(role, identityId, locale);
      if (StringUtils.isNotBlank(roleLink)) {
        matcher.appendReplacement(buf, Matcher.quoteReplacement(roleLink + mentionDelimiter(matcher)));
      }
    } catch (Exception e) {
      LOG.warn("Error while retrieving link for role {} ans pace with identity id {}",
               role,
               identityId,
               e);
    }
  }

  /**
   * Gives the text of the current mention match without its {@code @} and
   * without the delimiter the mention pattern consumed: a whitespace, or the
   * {@code <} of the tag that follows (as in {@code @alice</p>}). For a role
   * mention, the delimiter is removed after the space identity id, where it
   * sits.
   *
   * @param matcher the matcher positioned on a mention match
   * @return the mentioned username, or the role and space identity id joined by
   *         {@code :}
   */
  private static String mentionText(Matcher matcher) {
    String mention = matcher.group().substring(1).trim();
    return mention.endsWith("<") ? mention.substring(0, mention.length() - 1) : mention;
  }

  /**
   * Gives the role of the current role mention match: the mention text before
   * its last {@code :}, since the role itself may hold a {@code :}. The space
   * identity id is read from the pattern's own group, which is digits only.
   *
   * @param matcher the matcher positioned on a {@code ROLE_MENTION_PATTERN}
   *          match
   * @return the mentioned role, without its {@code @} and its space identity id
   */
  private static String mentionedRole(Matcher matcher) {
    String mention = mentionText(matcher);
    return mention.substring(0, mention.lastIndexOf(':'));
  }

  /**
   * Gives the text to write after a mention link: the mention patterns consume
   * the character that ends the mention, so a {@code <} that opens the next tag
   * (as in {@code @alice</p>}) is given back, while a whitespace or the end of
   * the text becomes a single space.
   *
   * @param matcher the matcher positioned on a mention match
   * @return {@code "<"} when the match ends on a tag opening, {@code " "}
   *         otherwise
   */
  private static String mentionDelimiter(Matcher matcher) {
    return matcher.group().endsWith("<") ? "<" : " ";
  }

  /**
   * Gives the mention a link displays.
   *
   * @param linkAttributes the attributes of the link's opening tag
   * @return the username, or the role and space identity id joined by
   *         {@code :}, null when the link isn't one of a mention
   */
  private static String getLinkedMention(String linkAttributes) {
    Map<String, String> attributes = new HashMap<>();
    Matcher matcher = ATTRIBUTE_PATTERN.matcher(linkAttributes);
    while (matcher.find()) {
      String value = matcher.group(2) == null ? matcher.group(3) : matcher.group(2);
      attributes.putIfAbsent(matcher.group(1).toLowerCase(Locale.ROOT), StringEscapeUtils.unescapeHtml4(value));
    }
    if (!ArrayUtils.contains(StringUtils.split(attributes.get("class")), MENTION_LINK_CLASS)) {
      return null;
    }
    String role = attributes.get("data-role");
    if (StringUtils.isNotBlank(role)) {
      return role + ":" + attributes.get("data-identity-id");
    }
    Matcher profile = PROFILE_PATTERN.matcher(StringUtils.defaultString(attributes.get("href")));
    return profile.find() ? profile.group(1) : null;
  }

  /**
   * Turns the mentions the sanitizer encoded back into the stored ones. Any
   * other encoded text stays as it is.
   *
   * @param message the text to save
   * @param storedMentions the stored mentions, by their lower case form
   * @return the text with its stored mentions decoded
   */
  private static String decodeMentions(String message, Map<String, String> storedMentions) {
    return ENCODED_MENTION_PATTERN.matcher(message).replaceAll(match -> {
      String mention = storedMentions.get(StringEscapeUtils.unescapeHtml4(match.group(1)).toLowerCase(Locale.ROOT));
      return Matcher.quoteReplacement(mention == null ? match.group() : "@" + mention);
    });
  }

  /**
   * Tells whether a text ends inside a mention: what follows would be read as
   * part of the name.
   *
   * @param text the text
   * @return true when a mention is still open at the end of the text
   */
  private static boolean endsWithMention(StringBuilder text) {
    for (int i = text.length() - 1; i >= 0; i--) {
      char character = text.charAt(i);
      if (character == '@') {
        return true;
      } else if (character > 127 || isMentionSpace(character) || "<>/%'\"=".indexOf(character) >= 0) {
        return false;
      }
    }
    return false;
  }

  /**
   * Tells whether a character is one of the whitespaces the mention patterns
   * end on, which a non-breaking space isn't.
   *
   * @param character the character that follows a mention
   * @return true when the mention ends there
   */
  private static boolean isMentionSpace(char character) {
    return character == ' ' || (character >= '\t' && character <= '\r');
  }

  private static boolean isUserEnabled(String username) {
    Identity identity = getIdentityManager().getOrCreateUserIdentity(username);
    return isIdentityEnabled(identity);
  }

  private static boolean isIdentityEnabled(Identity identity) {
    return identity != null && !identity.isDeleted() && identity.isEnable();
  }

  private static List<String> getTemplateParamKeysToFilter(ExoSocialActivity activity) {
    Map<String, String> templateParams = activity.getTemplateParams();
    ArrayList<String> keys = new ArrayList<>();

    if (templateParams != null && templateParams.containsKey(TEMPLATE_PARAM_TO_PROCESS)) {
      String[] templateParamKeys = activity.getTemplateParams().get(TEMPLATE_PARAM_TO_PROCESS).split(TEMPLATE_PARAM_LIST_DELIM);
      for (String key : templateParamKeys) {
        if (key.endsWith("\\")) {
          key = key.replace("\\", "");
        }
        if (templateParams.containsKey(key.replace("\\", ""))) {
          keys.add(key);
        }
      }
    }
    return keys;
  }

  private static IdentityManager getIdentityManager() {
    if (identityManager == null) {
      identityManager = ExoContainerContext.getService(IdentityManager.class);
    }
    return identityManager;
  }

}
