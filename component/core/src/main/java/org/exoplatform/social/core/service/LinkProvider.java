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
package org.exoplatform.social.core.service;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Validate;
import org.apache.commons.text.StringEscapeUtils;

import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Context;
import org.exoplatform.commons.api.settings.data.Scope;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.portal.localization.LocaleContextInfoUtils;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.resources.LocaleContextInfo;
import org.exoplatform.services.resources.LocalePolicy;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.model.AvatarAttachment;
import org.exoplatform.social.core.model.BannerAttachment;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.web.application.RequestContext;
import org.exoplatform.web.security.codec.CodecInitializer;
import org.exoplatform.web.security.security.TokenServiceInitializationException;
import org.exoplatform.web.url.navigation.NavigationResource;
import org.exoplatform.web.url.navigation.NodeURL;

import io.meeds.portal.permlink.model.PermanentLinkObject;
import io.meeds.portal.permlink.service.PermanentLinkService;
import io.meeds.portal.security.service.SecuritySettingService;
import io.meeds.social.core.identity.plugin.AccountKindPlugin;
import io.meeds.social.core.identity.service.AccountKindService;
import io.meeds.social.space.plugin.SpacePermanentLinkPlugin;
import io.meeds.social.usercard.service.UserCardSettingService;

import lombok.SneakyThrows;

/**
 * Builds and provides default links and links of users, spaces and activities.
 * Links are built basing on provided information as name or Id of the target user or space.
 * In case something is wrong when building, the default links will be returned.
 */
public class LinkProvider {
  private static final String LAST_MODIFIED_PARAM_PREFIX = "?lastModified=";
  public static final String RESOURCE_URL = "/social-resources";
  public static final String JAVASCRIPT_RESOURCE_URL = RESOURCE_URL + "/javascript/";

  public static final String PROFILE_DEFAULT_AVATAR_URL = "/platform-ui/skin/images/avatar/DefaultUserAvatar.png";
  public static final String SPACE_DEFAULT_AVATAR_URL = "/platform-ui/skin/images/avatar/DefaultSpaceAvatar.png";
  public static final String HAS_CONNECTION_ICON =
          RESOURCE_URL + "/platform-ui/skin/images/themes/default/social/skin/UIManageUsers/StatusIcon.png";
  public static final String WAITING_CONFIRMATION_ICON =
          RESOURCE_URL + "/platform-ui/skin/images/themes/default/social/skin/UIManageUsers/WaittingConfirm.png";
  public static final String SPACE_MANAGER_ICON =
          RESOURCE_URL + "/platform-ui/skin/images/themes/default/social/skin/UIManageSpaces/Manager.png";
  public static final String SPACE_MEMBER_ICON =
          RESOURCE_URL + "/platform-ui/skin/images/themes/default/social/skin/UIManageSpaces/Member.png";
  public static final String SPACE_WAITING_CONFIRM_ICON =
          RESOURCE_URL + "/platform-ui/skin/images/themes/default/social/skin/UIManageSpaces/WaitingConfirm.png";
  public static final String STARTER_ACTIVITY_AVATAR = "/platform-ui/skin/images/themes/default/social/skin/Activity/starterAvt.png";
  public static final String STARTER_ACTIVITY_IMAGE = "/platform-ui/skin/images/themes/default/social/skin/Activity/welcome-img.png";

  public static final String ROUTE_DELIMITER = "/";

  public static final long    DEFAULT_IMAGES_LAST_MODIFED = System.currentTimeMillis();

  public static final String  DEFAULT_IMAGE_REMOTE_ID     = "default-image";

  private static final Log    LOG                         = ExoLogger.getLogger(LinkProvider.class);

  private static final  String BASE_URL_SOCIAL_REST_API = "/v1/social";

  private static String        baseURLSocialUserRest;

  private static String        baseURLSocialSpaceRest;

  public static final String TYPE = "file";

  public static final String  BASE_URL_SITE_REST_API      = "/v1/social/sites";

  public static final String  ATTACHMENT_BANNER_TYPE      = "banner";

  private static final String PHONES_PROPERTY             = "phones";

  private static final String PHONE_PROPERTY_TYPE         = "call";

  private static final Scope  USER_CARD_SCOPE             = new Scope(Scope.GLOBAL.getName(), "UserCardSettings");

  private LinkProvider() {
  }

  /**
   * Gets URI to a space profile by its pretty name.
   *
   * @param prettyName The pretty name of space.
   * @return The URI.
   * @LevelAPI Platform
   * @since 1.2.0 GA
   */
  public static String getSpaceUri(final String prettyName) {
    SpaceService spaceService = CommonsUtils.getService(SpaceService.class);
    Space space = spaceService.getSpaceByPrettyName(prettyName);
    RequestContext ctx = RequestContext.getCurrentInstance();
    if (ctx != null && space != null) {
      NodeURL nodeURL = ctx.createURL(NodeURL.TYPE);
      NavigationResource resource = new NavigationResource(SiteType.GROUP, space.getGroupId(), space.getUrl());
      return nodeURL.setResource(resource).toString();
    } else {
      return null;
    }
  }

  /**
   * Gets URI to a user profile by username.
   *
   * @param username The name of user (remoteId).
   * @return The URI.
   * @LevelAPI Platform
   */
  public static String getProfileUri(final String username) {
    return buildProfileUri(username, null, null);
  }

  /**
   * Gets URI to a user profile by username and owner portal.
   *
   * @param username The name of user (remoteId).
   * @param portalOwner The portal owner (for example, classic or public).
   * @return The URI.
   * @LevelAPI Platform
   */
  public static String getProfileUri(final String username, final String portalOwner) {
    return buildProfileUri(username, null, portalOwner);
  }

  /**
   * Gets a link to the user profile.
   *
   * @param username The name of user (remoteId).
   * @return The link.
   * @LevelAPI Platform
   */
  public static String getProfileLink(final String username) {
    return getProfileLink(username, null);
  }

  /**
   * Gets a link to the user profile on a portal.
   *
   * @param username The name of user (remoteId).
   * @param portalOwner The portal owner (for example, classic or public).
   * @return The link.
   * @LevelAPI Platform
   */
  public static String getProfileLink(String username, String portalOwner) {
    Identity identity = getIdentityManager().getOrCreateIdentity(OrganizationIdentityProvider.NAME, username);
    Validate.notNull(identity, "Identity must not be null.");
    String lang = getCurrentUserLanguage(username);
    String fullName = identity.getProfile().getFullName();
    String avatarUrl = identity.getProfile().getAvatarUrl();
    if (identity.isDeleted()) {
      // a deleted user renders with the neutral default avatar and, when the
      // platform anonymizes deleted accounts, with the admin-configured label
      avatarUrl = PROFILE_DEFAULT_AVATAR_URL;
      SecuritySettingService securitySettingService = CommonsUtils.getService(SecuritySettingService.class);
      if (securitySettingService.isAccountDeletionAnonymizationEnabled()) {
        fullName = securitySettingService.getDeletedUserLabel(Locale.forLanguageTag(lang));
      }
    }
    //
    String configuredDomainUrl;
    try {
      configuredDomainUrl = CommonsUtils.getCurrentDomain();
    } catch (NullPointerException e) {
      configuredDomainUrl = null;
    }

    String accountKind = getDisplayedAccountKind(identity);
    PopoverProperties properties = getPopoverProperties(identity);
    StringBuilder profileLink = new StringBuilder("<a class=\"user-suggester\" href=\"");
    profileLink.append((configuredDomainUrl != null) ? configuredDomainUrl
                                                       : "")
               .append(buildProfileUri(identity.getRemoteId(),
                                       null,
                                       portalOwner))
               .append("\" target=\"_parent\"")
               .append(" v-identity-popover=\"")
               .append(getPopoverLiteralStart(identity.getId()))
               .append("username: '")
               .append(toPopoverValue(identity.getRemoteId()))
               .append("',")
               .append("fullName: '")
               .append(toPopoverValue(fullName))
               .append("',")
               .append("avatar: '")
               .append(toPopoverValue(avatarUrl))
               .append("',")
               .append("position: '")
               .append(toPopoverValue(properties.position()))
               .append("',")
               .append("external: '")
               .append(identity.getProfile().getProperty(Profile.EXTERNAL) != null && StringUtils.equals("true", String.valueOf(identity.getProfile().getProperty(Profile.EXTERNAL))))
               .append("',");
    if (accountKind != null) {
      profileLink.append("accountKind: '")
                 .append(toPopoverValue(accountKind))
                 .append("',");
    }
    profileLink.append("enabled: '")
               .append(identity.isEnable() && !identity.isDeleted())
               .append("',")
               .append("deleted: '")
               .append(identity.isDeleted())
               .append("',")
               .append("displayedEmail: '")
               .append(toPopoverValue(properties.email()))
               .append("',")
               .append("displayedPhone: '")
               .append(toPopoverValue(properties.phone()))
               .append("',")
               .append("}\"")
               .append(">")
               .append(StringEscapeUtils.escapeHtml4(fullName));
    if(identity.getProfile().getProperty("external") != null && identity.getProfile().getProperty("external").equals("true")){
      profileLink = profileLink.append("<span class=\"externalFlagClass\">").append(" (").append(getResourceBundleLabel(Locale.forLanguageTag(lang), "external.label.tag")).append(")").append("</span>");
    }
    if (accountKind != null) {
      profileLink.append("<span class=\"accountKindFlagClass text-light-color font-weight-regular\">")
                 .append(" (")
                 .append(StringEscapeUtils.escapeHtml4(getAccountKindLabel(Locale.forLanguageTag(lang), accountKind)))
                 .append(")")
                 .append("</span>");
    }
    return profileLink.append("</a>").toString();
  }

  /**
   * @param identityId an identity id
   * @return the start of the popover literal that the profile link of that
   *         identity carries, as it reads once HTML-unescaped
   */
  public static String getPopoverLiteralStart(String identityId) {
    return "{id: '" + toPopoverValue(identityId) + "',";
  }

  /**
   * The values of the profile properties that a profile link carries. A profile
   * link is the same text for every reader, so it carries a value only when the
   * readers who are neither its owner nor administrators are shown it, under the
   * rule of {@link ProfilePropertyService#isPropertyShown(long, String)}. A
   * platform with no such property setting carries the value. The properties the
   * owner hid are read once for the whole link.
   */
  private static PopoverProperties getPopoverProperties(Identity identity) {
    Profile profile = identity.getProfile();
    String position = profile.getPosition();
    Object email = profile.getProperty(Profile.DISPLAYED_EMAIL);
    Object phone = profile.getProperty(Profile.DISPLAYED_PHONE);
    if (StringUtils.isAllEmpty(position, Objects.toString(email, null), Objects.toString(phone, null))) {
      return new PopoverProperties(position, email, phone);
    }
    ProfilePropertyService profilePropertyService = CommonsUtils.getService(ProfilePropertyService.class);
    List<Long> hiddenPropertyIds = profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(identity.getId()));
    return new PopoverProperties(isShownInLink(profilePropertyService, Profile.POSITION, hiddenPropertyIds) ? position : null,
                                 isShownInLink(profilePropertyService, Profile.EMAIL, hiddenPropertyIds) ? email : null,
                                 getPopoverPhone(profile, profilePropertyService, hiddenPropertyIds, phone));
  }

  /**
   * The phone that a profile link carries: the displayed phone when it is the
   * number of a phone the link may carry, or when the link may carry every
   * phone of the profile, else the first number of the profile that it may
   * carry, if any. Numbers are compared by their digits and leading plus sign.
   * A phone is held by the phones property, by a property of the phone type, by
   * the property the user card displays as phone, or by a sub-field of one of
   * them; it is carried when its field and sub-field are shown, and none is
   * carried when the phones property isn't.
   */
  private static Object getPopoverPhone(Profile profile,
                                        ProfilePropertyService profilePropertyService,
                                        List<Long> hiddenPropertyIds,
                                        Object displayedPhone) {
    if (displayedPhone == null || StringUtils.isEmpty(displayedPhone.toString())) {
      return displayedPhone;
    }
    List<ProfilePropertySetting> settings = profilePropertyService.getPropertySettings();
    ProfilePropertySetting phones = findSetting(settings, PHONES_PROPERTY);
    if (phones != null && !isShownInLink(profilePropertyService, phones, hiddenPropertyIds)) {
      return null;
    }
    // the numbers of the profile, in their comparable form
    Map<String, String> shownNumbers = new LinkedHashMap<>();
    Map<String, String> otherNumbers = new LinkedHashMap<>();
    for (String fieldName : getPhoneFieldNames(settings)) {
      ProfilePropertySetting field = findSetting(settings, fieldName);
      boolean fieldShown = field == null || isShownInLink(profilePropertyService, field, hiddenPropertyIds);
      Object value = profile.getProperty(fieldName);
      if (value instanceof List<?> entries) {
        for (Object entry : entries) {
          if (entry instanceof Map<?, ?> phone) {
            ProfilePropertySetting subField = findSubSetting(settings, fieldName, Objects.toString(phone.get("key"), null));
            boolean shown = fieldShown
                && (subField == null || isShownInLink(profilePropertyService, subField, hiddenPropertyIds));
            addNumber(shown ? shownNumbers : otherNumbers, phone.get("value"));
          }
        }
      } else {
        addNumber(fieldShown ? shownNumbers : otherNumbers, value);
      }
    }
    // a number matching no phone may be another writing of a phone not shown
    if (otherNumbers.isEmpty() || shownNumbers.containsKey(toComparableNumber(displayedPhone.toString()))) {
      return displayedPhone;
    }
    return shownNumbers.values().stream().findFirst().orElse(null);
  }

  /**
   * The names of the properties that hold phone numbers: the phones property,
   * the properties of the phone type, the one the user card displays as phone,
   * and their sub-fields.
   */
  private static Set<String> getPhoneFieldNames(List<ProfilePropertySetting> settings) {
    Set<String> fieldNames = new LinkedHashSet<>();
    fieldNames.add(PHONES_PROPERTY);
    settings.stream()
            .filter(setting -> PHONE_PROPERTY_TYPE.equals(setting.getPropertyType()))
            .forEach(setting -> fieldNames.add(setting.getPropertyName()));
    SettingValue<?> cardPhoneField = CommonsUtils.getService(SettingService.class)
                                                 .get(Context.GLOBAL, USER_CARD_SCOPE, UserCardSettingService.PHONE_KEY);
    if (cardPhoneField != null && cardPhoneField.getValue() != null) {
      fieldNames.add(cardPhoneField.getValue().toString());
    }
    Set<Long> fieldIds = settings.stream()
                                 .filter(setting -> fieldNames.contains(setting.getPropertyName()))
                                 .map(ProfilePropertySetting::getId)
                                 .collect(Collectors.toSet());
    settings.stream()
            .filter(setting -> setting.getParentId() != null && fieldIds.contains(setting.getParentId()))
            .forEach(setting -> fieldNames.add(setting.getPropertyName()));
    return fieldNames;
  }

  private static void addNumber(Map<String, String> numbers, Object value) {
    if (value instanceof String number && StringUtils.isNotBlank(number)) {
      numbers.putIfAbsent(toComparableNumber(number), number.trim());
    }
  }

  /**
   * The digits of a number with its leading plus sign, so that two writings of
   * one number compare as equal. A text without digits is compared as is.
   */
  private static String toComparableNumber(String number) {
    String trimmed = number.trim();
    String digits = StringUtils.getDigits(trimmed);
    if (digits.isEmpty()) {
      return trimmed;
    }
    return trimmed.startsWith("+") ? "+" + digits : digits;
  }

  private static ProfilePropertySetting findSetting(List<ProfilePropertySetting> settings, String name) {
    return settings.stream()
                   .filter(setting -> name.equals(setting.getPropertyName()))
                   .findFirst()
                   .orElse(null);
  }

  /**
   * The setting of an entry of a list property, whose key names it with or
   * without the parent's prefix.
   */
  private static ProfilePropertySetting findSubSetting(List<ProfilePropertySetting> settings, String parentName, String key) {
    if (key == null) {
      return null;
    }
    ProfilePropertySetting setting = findSetting(settings, parentName + "." + key);
    return setting == null ? findSetting(settings, key) : setting;
  }

  private static boolean isShownInLink(ProfilePropertyService profilePropertyService,
                                       String propertyName,
                                       List<Long> hiddenPropertyIds) {
    ProfilePropertySetting setting = profilePropertyService.getProfileSettingByName(propertyName);
    return setting == null
        || (isShownInLink(profilePropertyService, setting, hiddenPropertyIds)
            && (!Profile.EMAIL.equals(propertyName) || setting.isActive()));
  }

  /**
   * A property is shown when its setting is visible and its owner didn't hide
   * it, a sub-field only when the same holds for its parent.
   */
  private static boolean isShownInLink(ProfilePropertyService profilePropertyService,
                                       ProfilePropertySetting setting,
                                       List<Long> hiddenPropertyIds) {
    if (!setting.isVisible() || hiddenPropertyIds.contains(setting.getId())) {
      return false;
    }
    Long parentId = setting.getParentId();
    if (parentId == null || parentId == 0) {
      return true;
    }
    ProfilePropertySetting parent = profilePropertyService.getProfileSettingById(parentId);
    return !hiddenPropertyIds.contains(parentId) && (parent == null || parent.isVisible());
  }

  /**
   * Escapes a value of the {@code v-identity-popover} object literal built by
   * {@link #getProfileLink(String, String)}: a single-quoted JavaScript string
   * inside a double-quoted HTML attribute. The value is escaped for the
   * JavaScript string first, then for the HTML attribute, which the browser
   * decodes before Vue evaluates the literal. In the JavaScript string, {@code <}
   * and {@code >} are written as unicode escapes, so that the attribute holds
   * none of the markup sequences ({@code -->}, {@code ]>}, {@code </script})
   * for which an HTML sanitizer drops it. A null value is an empty string.
   * Content rendered as raw HTML is not compiled by Vue: there, the popover
   * module reads the literal itself (parseIdentityPopoverValue in
   * vue-apps/popover/main.js), so an escape added here must be undone there.
   */
  static String toPopoverValue(Object value) {
    if (value == null) {
      return "";
    }
    return String.valueOf(value)
                 .replace("\\", "\\\\")
                 .replace("'", "\\'")
                 .replace("\r", "\\r")
                 .replace("\n", "\\n")
                 .replace("\u2028", "\\u2028")
                 .replace("\u2029", "\\u2029")
                 .replace("<", "\\u003C")
                 .replace(">", "\\u003E")
                 .replace("&", "&amp;")
                 .replace("\"", "&quot;");
  }

  public static String getGroupRoleLink(String role, String identityId, Locale locale) {
    Identity identity = getIdentityManager().getIdentity(Long.parseLong(identityId));

    StringBuilder profileLink = new StringBuilder("<a class=\"user-suggester group-role-mention\" ");
    return profileLink.append("href=\"")
                      .append(getGroupUrl(identity, role))
                      .append("\" data-identity-id=\"")
                      .append(identityId)
                      .append("\"")
                      .append(" data-role=\"")
                      .append(role)
                      .append("\">")
                      .append("<i aria-hidden=\"true\" class=\"me-1 v-icon fa ")
                      .append(getRoleIcon(role))
                      .append("\" style=\"font-size: var(--appTextFontSize, var(--allPagesBaseTextFontSize, 16px));\"></i>")
                      .append(getGroupRoleLabel(role, locale))
                      .append("</a>")
                      .toString();
  }

  public static String getGroupRoleLabel(String role, Locale locale) {
    if (locale == null) {
      locale = getDefaultLocale();
    }
    return new StringBuilder().append("<span class=\"group-role-label\">")
                              .append(getResourceBundleLabel(locale, role + "s"))
                              .append("</span>")
                              .toString();
  }

  /**
   * Gets an absolute profile URL of a user.
   *
   * @param userName The name of user (remoteId).
   * @param portalName The name of current portal.
   * @param portalOwner The portal owner (for example, classic or public).
   * @param host The name of the provided host.
   * @return The absolute profile URL.
   * @LevelAPI Platform
   */
  public static String getAbsoluteProfileUrl(final String userName, final String portalName,
                                             final String portalOwner, final String host) {
    return host + buildProfileUri(userName, portalName, portalOwner);
  }

  /**
   * Gets the activity URI of a user.
   * 
   * @param remoteId Name of the user, for example root.
   * @return The activity link.
   * @LevelAPI Platform
   */
  public static String getUserActivityUri(final String remoteId) {
    return getActivityUri(OrganizationIdentityProvider.NAME,remoteId);
  }

  /**
   * Gets URI to a user profile.
   *
   * @param remoteId The name of user (remoteId), for example root.
   * @return The link to profile of provided user.
   * @LevelAPI Platform
   */
  public static String getUserProfileUri(final String remoteId) {
    return getBaseUri(null, null) + "/profile" + ROUTE_DELIMITER + remoteId;
  }

  /**
   * Gets URI to an activity stream of space or user.
   *
   * @param providerId The provider information.
   * @param remoteId Id of the target identity, for example organization:root or space:abc_def.
   * @return The link to activity of provided user on the provided provider.
   * @LevelAPI Platform
   */
  public static String getActivityUri(final String providerId, final String remoteId) {
    final String prefix = getBaseUri(null, null) + "/";
    if (providerId.equals(OrganizationIdentityProvider.NAME)) {
      return String.format("%sactivities/%s",prefix,remoteId);
    } else if (providerId.equals(SpaceIdentityProvider.NAME)) {
      return String.format("/%s/g/:spaces:%s/%s",getPortalName(null),remoteId,remoteId);
    } else {
      LOG.warn("Failed to getActivityLink with providerId: " + providerId);
    }
    return null;
  }
  
  /**
   * @param activityId
   * @return
   */
  public static String getSingleActivityUrl(String activityId) {
    return getBaseUri(null, null) + "/activity?id=" + activityId;
  }

  /**
   * Gets an activity URI of the space.
   *
   * @param remoteId The Id of target space.
   * @param groupId The group Id of target space.
   * @return The URI.
   * @LevelAPI Platform
   * @since 1.2.8
   */
  public static String getActivityUriForSpace(final String remoteId, final String groupId) {
    return String.format("/%s/g/:spaces:%s/%s", getPortalName(null), groupId, remoteId);
  }

  /**
   * Gets space Link
   * @param spaceId target spaceId
   * @return space link
   */
  public static String getSpaceLink(String spaceId) throws ObjectNotFoundException {
    return CommonsUtils.getService(PermanentLinkService.class).getLink(new PermanentLinkObject("space", spaceId));
  }

  /**
   * Builds a profile URI from userName and portalOwner.
   *
   * @param userName The name of user.
   * @param portalName The name of portal.
   * @param portalOwner The owner of portal (for example, classic or public).
   *        
   * @return The profile URI.
   */
  private static String buildProfileUri(final String userName, final String portalName, String portalOwner) {
    return getBaseUri(portalName, portalOwner) + "/profile" + ROUTE_DELIMITER + userName;
  }

  /**
   * Builds a profile URI from userName and portalName and portalOwner.
   *
   * @param portalName The name of portal.
   * @param portalOwner The owner of portal (for example, classic or public).
   *        
   * @return The profile URI.
   */
  private static String getBaseUri(final String portalName, String portalOwner) {
    return "/" + getPortalName(portalName) + "/" + getPortalOwner(portalOwner);
  }

  /**
   * @return the link of notification settings page
   */
  public static String getUserNotificationSettingUri() {
    return getBaseUri(null, null) + "/settings";
  }

  /**
   * Gets the link of all spaces page
   *
   * @return
   */
  public static String getRedirectUri(String type) {
    if (type.isEmpty()) {
      return getBaseUri(null, null);
    }
    return getBaseUri(null, null) + "/" + type;
  }

  /**
   * Gets an IdentityManager instance.
   *
   * @return The IdentityManager.
   */
  public static IdentityManager getIdentityManager() {
    return CommonsUtils.getService(IdentityManager.class);
  }

  public static SpaceService getSpaceService() {
    return ExoContainerContext.getService(SpaceService.class);
  }

  /**
   * Builds the avatar URL for a given profile
   * @param providerId
   * @param remoteId
   * @param lastModifiedDate last modified date of avatar
   * @return
   */
  public static String buildAvatarURL(String providerId, String remoteId, Long lastModifiedDate) {
    return buildAttachmentUrl(providerId, remoteId, false, lastModifiedDate, AvatarAttachment.TYPE);
  }

  public static String buildAvatarURL(String providerId, String id, boolean byId, Long lastModifiedDate) {
    return buildAttachmentUrl(providerId, id, byId, lastModifiedDate, AvatarAttachment.TYPE);
  }

  /**
   * Builds the banner URL for a given profile
   * @param providerId
   * @param id
   * @param lastModifiedDate last modified date of avatar
   * @return
   */
  public static String buildBannerURL(String providerId, String id, Long lastModifiedDate) {
    return buildAttachmentUrl(providerId, id, false, lastModifiedDate, BannerAttachment.TYPE);
  }

  public static String buildBannerURL(String providerId, String id, boolean byId, Long lastModifiedDate) {
    return buildAttachmentUrl(providerId, id, byId, lastModifiedDate, BannerAttachment.TYPE);
  }

  private static String buildAttachmentUrl(String providerId,
                                           String id,
                                           boolean byId,
                                           Long lastModifiedDate,
                                           String type) {
    if (providerId == null || id == null) {
      return null;
    } else if (providerId.equals("spaceTemplates")) {
      return new StringBuilder(getBaseURLSocialRest())
                                                      .append("/")
                                                      .append(providerId)
                                                      .append("/")
                                                      .append(id)
                                                      .append("/")
                                                      .append(type)
                                                      .append(LAST_MODIFIED_PARAM_PREFIX)
                                                      .append(DEFAULT_IMAGES_LAST_MODIFED)
                                                      .toString();
    }

    try {
      id = URLEncoder.encode(id, "UTF-8");
    } catch (UnsupportedEncodingException ex) {
      LOG.warn("Failure to encode username for build URL", ex);
    }

    if (lastModifiedDate == null || lastModifiedDate <= 0 || lastModifiedDate == DEFAULT_IMAGES_LAST_MODIFED) {
      id = DEFAULT_IMAGE_REMOTE_ID;
      lastModifiedDate = DEFAULT_IMAGES_LAST_MODIFED;
    }

    String lastModifiedString = String.valueOf(lastModifiedDate);
    String token = generateAttachmentToken(providerId, id, type, lastModifiedString);
    if (StringUtils.isNotBlank(token)) {
      try {
        token = URLEncoder.encode(token, "UTF8");
      } catch (UnsupportedEncodingException e) {
        LOG.warn("Error encoding token", e);
        token = StringUtils.EMPTY;
      }
    }

    if (providerId.equals(OrganizationIdentityProvider.NAME)) {
      StringBuilder urlBuilder = new StringBuilder(getBaseURLSocialUserRest());
      urlBuilder.append("/")
                .append(id)
                .append("/")
                .append(type)
                .append(LAST_MODIFIED_PARAM_PREFIX)
                .append(lastModifiedString)
                .append("&r=")
                .append(token);
      if (byId) {
        urlBuilder.append("&byId=true");
      }
      return urlBuilder.toString();
    } else if (providerId.equals(SpaceIdentityProvider.NAME)) {
      StringBuilder urlBuilder = new StringBuilder(getBaseURLSocialSpaceRest());
      urlBuilder.append("/")
                .append(id)
                .append("/")
                .append(type)
                .append(LAST_MODIFIED_PARAM_PREFIX)
                .append(lastModifiedString)
                .append("&r=")
                .append(token);
      if (byId) {
        urlBuilder.append("&byId=true");
      }
      return urlBuilder.toString();
    } else {
      return null;
    }
  }

  public static String generateAttachmentToken(String providerId,
                                               String remoteId,
                                               String attachmentType,
                                               String lastModifiedDate) {
    String token = null;
    CodecInitializer codecInitializer = ExoContainerContext.getService(CodecInitializer.class);
    if (codecInitializer == null) {
      LOG.debug("Can't find an instance of CodecInitializer, an empty token will be generated");
      token = StringUtils.EMPTY;
    } else {
      try {
        String tokenPlain = attachmentType + ":" + providerId + ":" + remoteId + ":" + lastModifiedDate;
        token = codecInitializer.getCodec().encode(tokenPlain);
      } catch (TokenServiceInitializationException e) {
        LOG.warn("Error generating token of {} for identity '{}:{}'. An empty token will be used", attachmentType, remoteId, e);
        token = StringUtils.EMPTY;
      }
    }
    return token;
  }

  public static boolean isAttachmentTokenValid(String token,
                                               String providerId,
                                               String remoteId,
                                               String attachmentType,
                                               String lastModifiedDate) {
    if (StringUtils.isBlank(token)) {
      LOG.warn("An empty token is used for {} for identity '{}:{}'", attachmentType, remoteId);
      return false;
    }
    String validToken = generateAttachmentToken(providerId, remoteId, attachmentType, lastModifiedDate);
    return StringUtils.equals(validToken, token);
  }

  /**
   * Gets a portal owner. If the parameter is null or "", the method returns a default portal owner.
   *
   * @param portalOwner The owner of portal (for example, classic or public).
   * @return The portal owner.
   */
  public static String getPortalOwner(String portalOwner) {
    if (portalOwner == null || portalOwner.trim().length() == 0) {
      portalOwner = CommonsUtils.getCurrentPortalOwner();
    }
    return portalOwner;
  }

  /**
   * Gets a portal name. If the parameter is null or "", the method returns a default portal name.
   * 
   * @param portalName The name of portal.
   * @return The portal name.
   */
  public static String getPortalName(String portalName) {
    if (portalName == null || portalName.trim().length() == 0) {
      return PortalContainer.getCurrentPortalContainerName();
    }
    return portalName;
  }

  public static String getBaseURLSocialSpaceRest() {
    if (baseURLSocialSpaceRest == null) {
      baseURLSocialSpaceRest = getBaseURLSocialRest() + "/spaces";
    }
    return baseURLSocialSpaceRest;
  }

  public static String getBaseURLSocialUserRest() {
    if (baseURLSocialUserRest == null) {
      baseURLSocialUserRest = getBaseURLSocialRest() + "/users";
    }
    return baseURLSocialUserRest;
  }

  public static String getBaseURLSocialRest() {
    return "/" + PortalContainer.getCurrentPortalContainerName() + "/" + PortalContainer.getCurrentRestContextName() + BASE_URL_SOCIAL_REST_API;
  }

  /**
   * Gets platform language of current user. In case of any errors return null.
   *
   * @return the platform language
   */
  public static String getCurrentUserLanguage(String userId) {
    try {
      LocaleContextInfo localeCtx = LocaleContextInfoUtils.buildLocaleContextInfo(userId);
      LocalePolicy localePolicy = ExoContainerContext.getCurrentContainer().getComponentInstanceOfType(LocalePolicy.class);
      String lang = null;
      if(localePolicy != null) {
        Locale locale = localePolicy.determineLocale(localeCtx);
        lang = locale.toString();
      }
      return lang;
    } catch (Exception e) {
      LOG.error("Error searching user " + userId, e);
      return null;
    }
  }

  /**
   * Gives the account kind an identity shows next to its name: the kind
   * stored on its profile, when an add-on declares it.
   *
   * @param identity the identity
   * @return the account kind, null when the identity shows none
   */
  public static String getDisplayedAccountKind(Identity identity) {
    return identity == null ? null : getDisplayedAccountKind(identity.getProfile());
  }

  /**
   * Gives the account kind a profile shows next to its name: the kind stored
   * on it, when an add-on declares it.
   *
   * @param profile the profile
   * @return the account kind, null when the profile shows none
   */
  public static String getDisplayedAccountKind(Profile profile) {
    AccountKindService accountKindService = ExoContainerContext.getService(AccountKindService.class);
    return accountKindService == null ? null : accountKindService.getDisplayedKind(profile);
  }

  /**
   * Gives the label shown next to the name of an account of a kind, read in
   * the shared resource bundles where the add-on declaring the kind ships it.
   *
   * @param locale the locale of the label
   * @param kind the account kind
   * @return the label, or its key when no shared bundle holds it
   */
  public static String getAccountKindLabel(Locale locale, String kind) {
    return getResourceBundleLabel(locale, AccountKindPlugin.getLabelKey(kind));
  }

  /**
   * Gets the resource bundle label.
   *
   * @return the label
   */
  public static String getResourceBundleLabel(Locale locale, String label) {
    ResourceBundleService resourceBundleService =  ExoContainerContext.getService(ResourceBundleService.class);
    try {
      return resourceBundleService.getResourceBundle(resourceBundleService.getSharedResourceBundleNames(), locale).getString(label);
    } catch (MissingResourceException e) {
      return label;
    }
  }

  public static Locale getDefaultLocale() {
    LocaleConfigService localeConfigService =  ExoContainerContext.getService(LocaleConfigService.class);
    return localeConfigService.getDefaultLocaleConfig().getLocale();
  }

  public static String getBaseURLSiteRest() {
    return "/" + PortalContainer.getCurrentPortalContainerName() + "/" + PortalContainer.getCurrentRestContextName()
        + BASE_URL_SITE_REST_API;
  }

  public static String buildSiteBannerUrl(String siteName, long bannerFileId) {
    if (StringUtils.isBlank(siteName)) {
      return null;
    }
    boolean isDefault = bannerFileId == 0 ;
    String bannerParam = isDefault ? " " : "&bannerId=" + bannerFileId;
    return new StringBuilder(getBaseURLSiteRest()).append("/")
                                                  .append(siteName)
                                                  .append("/")
                                                  .append(ATTACHMENT_BANNER_TYPE)
                                                  .append("?isDefault=")
                                                  .append(isDefault)
                                                  .append(bannerParam)
                                                  .toString();

  }

  @SneakyThrows
  private static String getGroupUrl(Identity identity, String role) {
    if (!identity.isSpace()) {
      return "#";
    } else {
      String configuredDomainUrl;
      try {
        configuredDomainUrl = CommonsUtils.getCurrentDomain();
      } catch (Exception e) {
        configuredDomainUrl = "";
      }

      PermanentLinkObject object = new PermanentLinkObject(SpacePermanentLinkPlugin.OBJECT_TYPE, identity.getRemoteId());
      object.addParameter(SpacePermanentLinkPlugin.APPLICATION_URI, "members");
      object.addParameter(SpacePermanentLinkPlugin.URI_HASH, role);
      PermanentLinkService permanentLinkService = ExoContainerContext.getService(PermanentLinkService.class);
      return configuredDomainUrl + permanentLinkService.getLink(object);
    }
  }

  private static String getRoleIcon(String role) {
    return switch (role) {
    case "member": {
      yield "fa-users";
    }
    case "manager": {
      yield "fa-user-cog";
    }
    case "redactor": {
      yield "fa-user-edit";
    }
    case "publisher": {
      yield "fa-paper-plane";
    }
    default:
      yield "";
    };
  }

}
