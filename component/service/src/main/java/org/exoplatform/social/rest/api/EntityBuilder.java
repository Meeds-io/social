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
package org.exoplatform.social.rest.api;

import static org.exoplatform.portal.mop.rest.EntityBuilder.toUserNodeRestEntity;
import static org.exoplatform.social.core.plugin.SiteTranslationPlugin.SITE_OBJECT_TYPE;
import static org.exoplatform.social.core.plugin.SiteTranslationPlugin.SITE_LABEL_FIELD_NAME;
import static org.exoplatform.social.core.plugin.SiteTranslationPlugin.SITE_DESCRIPTION_FIELD_NAME;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.Response.ResponseBuilder;
import javax.ws.rs.core.UriInfo;

import io.meeds.portal.security.service.SecuritySettingService;
import io.meeds.social.html.model.HtmlTransformerContext;
import io.meeds.social.html.utils.HtmlUtils;
import io.meeds.social.reaction.service.ReactionService;
import io.meeds.social.reaction.storage.ReactionStorage;
import io.meeds.social.report.service.ActivityReportService;
import io.meeds.social.translation.service.TranslationService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.api.notification.model.UserSetting;
import org.exoplatform.commons.api.notification.service.setting.UserSettingService;
import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.application.localization.LocalizationFilter;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.UserPortalConfig;
import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.localization.LocaleContextInfoUtils;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.Visibility;
import org.exoplatform.portal.mop.navigation.Scope;
import org.exoplatform.portal.mop.rest.model.UserNodeRestEntity;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.mop.user.UserNavigation;
import org.exoplatform.portal.mop.user.UserNode;
import org.exoplatform.portal.mop.user.UserNodeFilterConfig;
import org.exoplatform.portal.mop.user.UserPortal;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.services.organization.UserStatus;
import org.exoplatform.services.rest.ApplicationContext;
import org.exoplatform.services.rest.impl.ApplicationContextImpl;
import org.exoplatform.services.rest.impl.provider.JsonEntityProvider;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.social.common.RealtimeListAccess;
import org.exoplatform.social.core.activity.model.ActivitySearchResult;
import org.exoplatform.social.core.activity.model.ActivityStream;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.SubCommentsPreview;
import org.exoplatform.social.core.binding.model.GroupSpaceBinding;
import org.exoplatform.social.core.binding.model.GroupSpaceBindingOperationReport;
import org.exoplatform.social.core.binding.spi.GroupSpaceBindingService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.web.login.recovery.PasswordRecoveryService;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.manager.RelationshipManager;
import org.exoplatform.social.core.processor.I18NActivityProcessor;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.profilelabel.ProfileLabelService;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertyOption;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.core.relationship.model.Relationship;
import org.exoplatform.social.core.relationship.model.Relationship.Type;
import org.exoplatform.social.core.service.LinkProvider;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.utils.MentionUtils;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.social.metadata.favorite.model.Favorite;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataKey;
import org.exoplatform.social.metadata.model.MetadataObject;
import org.exoplatform.social.notification.service.SpaceWebNotificationService;
import org.exoplatform.social.rest.entity.*;
import org.exoplatform.social.rest.impl.spacemembership.SpaceMembershipRest.MembershipType;
import org.exoplatform.social.service.rest.Util;
import org.exoplatform.social.service.rest.api.VersionResources;
import org.exoplatform.ws.frameworks.json.impl.JsonDefaultHandler;
import org.exoplatform.ws.frameworks.json.impl.JsonException;
import org.exoplatform.ws.frameworks.json.impl.JsonParserImpl;
import org.exoplatform.ws.frameworks.json.impl.ObjectBuilder;

public class EntityBuilder {

  private static final Log                LOG                                        = ExoLogger.getLogger(EntityBuilder.class);

  /** Group Space Binding */
  public static final String              GROUP_SPACE_BINDING_REPORT_OPERATIONS_TYPE = "groupSpaceBindingReportOperations";

  public static final String              USERS_TYPE                                 = "users";

  public static final String              USERS_RELATIONSHIP_TYPE                    = "usersRelationships";

  public static final String              USER_ACTIVITY_TYPE                         = "user";

  public static final String              IDENTITIES_TYPE                            = "identities";

  public static final String              SPACES_TYPE                                = "spaces";

  public static final String              CREATED_DATE                               = "createdDate";

  public static final String              SPACES_MEMBERSHIP_TYPE                     = "spacesMemberships";

  public static final String              SPACE_ACTIVITY_TYPE                        = "space";

  public static final String              ACTIVITIES_TYPE                            = "activities";

  public static final String              ACTIVITY_IDS_TYPE                          = "activityIds";

  public static final String              COMMENTS_TYPE                              = "comments";

  public static final String              COMMENTS_PREVIEW_TYPE                      = "commentsPreview";

  public static final int                 COMMENTS_PREVIEW_LIMIT                     = 2;

  public static final int                 COMMENTS_PREVIEW_REPLIES_LIMIT             = 5;

  public static final String              LIKES_TYPE                                 = "likes";

  public static final int                 REACTIONS_PUBLISHED_LIMIT                  = 100;

  public static final String              LIKES_COUNT_TYPE                           = "likesCount";

  public static final String              COMMENTS_COUNT_TYPE                        = "commentsCount";

  public static final String              KEY                                        = "key";

  public static final String              VALUE                                      = "value";

  /** Link header next relation. */
  private static final String             NEXT_ACTION                                = "next";

  /** Link header previous relation. */
  private static final String             PREV_ACTION                                = "prev";

  /** Link header first relation. */
  private static final String             FIRST_ACTION                               = "first";

  /** Link header last relation. */
  private static final String             LAST_ACTION                                = "last";

  /** Link header name. */
  private static final String             LINK                                       = "Link";

  /** Group Space Binding */
  public static final String              GROUP_SPACE_BINDING_TYPE                   = "groupSpaceBindings";

  /** Child Groups of group root */
  public static final String              ORGANIZATION_GROUP_TYPE                    = "childGroups";

  public static final String              MANAGER                                    = "manager";

  public static final String              REDACTOR_MEMBERSHIP                        = "redactor";

  public static final String              PUBLISHER_MEMBERSHIP                       = "publisher";

  public static final CacheControl        NO_CACHE_CC                                = new CacheControl();

  public static final String              GROUP                                      = "group";

  private static final JsonEntityProvider JSON_ENTITY_PROVIDER                       = new JsonEntityProvider();

  public static final String              SETTINGS                                   = "settings";

  public static final String              USER_CARD_SETTINGS                         = "UserCardSettings";

  private static final String             PROFILE_PROPERTY_FIELD_NAME                = "optionValue";

  private static final String             PROFILE_PROPERTY_OBJECT_TYPE               = "propertySettingOption";

  private static final String             DEFAULT_TITLE_PARAM                        = "default_title";

  private static final String             COMMENT_PARAM                              = "comment";

  public static final String              TOTAL_COMMENTS_COUNT                       = "totalCommentsCount";

  public static final String              VIEWERS_COUNT                              = "viewersCount";

  private static final int                DEFAULT_LIKERS_LIMIT                       = 4;

  private static UserPortalConfigService  userPortalConfigService;

  private static LayoutService            layoutService;

  private static SettingService           settingService;

  private static UserACL                  userACL;

  private static ProfilePropertyService   profilePropertyService;

  static {
    NO_CACHE_CC.setNoCache(true);
    NO_CACHE_CC.setNoStore(true);
  }

  private static SpaceService        spaceService;

  private static OrganizationService organizationService;

  private static PasswordRecoveryService passwordRecoveryService;

  private static RelationshipManager relationshipManager;

  private static IdentityManager     identityManager;

  private static ActivityManager     activityManager;

  private static TranslationService  translationService;

  private static MetadataService     metadataService;

  private EntityBuilder() {
    // Static class for utilities, thus a private constructor is declared
  }

  /**
   * Get a IdentityEntity from an identity in order to build a json object for
   * the rest service
   *
   * @param identity the provided identity
   * @param restPath base REST path
   * @param expand which fields to expand from profile or space
   * @return a hash map
   */
  public static IdentityEntity buildEntityIdentity(Identity identity, String restPath, String expand) {
    IdentityEntity identityEntity = new IdentityEntity(identity.getId());
    identityEntity.setHref(RestUtils.getRestUrl(IDENTITIES_TYPE, identity.getId(), restPath));
    identityEntity.setProviderId(identity.getProviderId());
    identityEntity.setGlobalId(identity.getGlobalId());
    identityEntity.setRemoteId(identity.getRemoteId());
    identityEntity.setDeleted(identity.isDeleted());
    if (identity.isSpace()) {
      Space space = getSpaceService().getSpaceByPrettyName(identity.getRemoteId());
      identityEntity.setSpace(buildEntityFromSpace(space, getCurrentUserName(), restPath, expand));
    } else {
      identityEntity.setProfile(buildEntityProfile(identity.getProfile(), restPath, expand));
    }
    updateCachedEtagValue(getEtagValue(identity.getId()));
    return identityEntity;
  }

  public static IdentityEntity buildEntityIdentity(String userName, String restPath, String expand) {
    IdentityManager identityManager = getIdentityManager();
    Identity userIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, userName);
    return buildEntityIdentity(userIdentity, restPath, expand);
  }

  public static ProfileEntity buildEntityProfile(Space space, Profile profile, String path, String expand) {
    return buildEntityProfile(space, profile, path, expand, getGroupBoundPredicate(space));
  }

  private static ProfileEntity buildEntityProfile(Space space,
                                                  Profile profile,
                                                  String path,
                                                  String expand,
                                                  Predicate<String> groupBound) {
    ProfileEntity entity = buildEntityProfile(profile, path, expand);
    String userId = profile.getIdentity().getRemoteId();
    entity.setIsManager(getSpaceService().isManager(space, userId));
    entity.setIsSpaceRedactor(getSpaceService().isRedactor(space, userId));
    entity.setIsSpacePublisher(getSpaceService().isPublisher(space, userId));
    entity.setIsMember(getSpaceService().isMember(space, userId));
    entity.setIsInvited(getSpaceService().isInvitedUser(space, userId));
    entity.setIsPending(getSpaceService().isPendingUser(space, userId));
    if (isGroupBindingExpanded(expand)) {
      entity.setIsGroupBound(groupBound.test(userId));
    }
    return entity;
  }

  private static boolean isGroupBindingExpanded(String expand) {
    String[] expandArray = StringUtils.split(expand, ",");
    return ArrayUtils.contains(expandArray, "binding") || ArrayUtils.contains(expandArray, "all");
  }

  /**
   * Whether a group brought a user into the space, asked for that user alone
   */
  private static Predicate<String> getGroupBoundPredicate(Space space) {
    return username -> CommonsUtils.getService(GroupSpaceBindingService.class)
                                   .countUserBindings(space.getId(), username) > 0;
  }

  /**
   * Whether a group brought a user into the space, asked once for all the listed
   * users when the expand asks for it, and alone for a user the list doesn't
   * name as written
   */
  private static Predicate<String> getGroupBoundPredicate(Space space, Collection<String> usernames, String expand) {
    Predicate<String> askedAlone = getGroupBoundPredicate(space);
    if (!isGroupBindingExpanded(expand)) {
      return askedAlone;
    }
    Set<String> listedUsernames = new LinkedHashSet<>(usernames);
    Set<String> boundUsernames = CommonsUtils.getService(GroupSpaceBindingService.class)
                                             .getBoundUsers(space.getId(), listedUsernames);
    return username -> listedUsernames.contains(username) ? boundUsernames.contains(username) : askedAlone.test(username);
  }

  /**
   * Same as {@link #getGroupBoundPredicate(Space, Collection, String)} for
   * memberships, which carry a profile only when their user is expanded
   */
  private static Predicate<String> getMembershipGroupBoundPredicate(Space space, Collection<String> usernames, String expand) {
    return ArrayUtils.contains(StringUtils.split(expand, ","), USERS_TYPE) ? getGroupBoundPredicate(space, usernames, expand)
                                                                           : getGroupBoundPredicate(space);
  }

  public static ProfileEntity buildEntityProfile(Profile profile, String expand) {
    return buildEntityProfile(profile, null, expand);
  }

  public static ProfileEntity buildEntityProfile(Profile profile, String restPath, String expand) { // NOSONAR
    return buildEntityProfile(profile, restPath, null, expand);
  }

  /**
   * Builds the REST entity of a user profile. The {@code external} flag is
   * always present, as the string {@code "true"} or {@code "false"} the
   * clients compare against; the {@code accountKind} is present only for an
   * account of a kind an add-on declares.
   *
   * @param profile the user profile
   * @param restPath the REST path the entity links are built from
   * @param groupIds a single group id whose roles of the user the entity
   *          carries, null or any other size for none
   * @param expand the comma-separated fields to expand
   * @return the profile entity
   */
  public static ProfileEntity buildEntityProfile(Profile profile, String restPath, List<String> groupIds, String expand) { // NOSONAR
    ProfileEntity userEntity = new ProfileEntity(profile.getId());
    userEntity.setHref(RestUtils.getRestUrl(USERS_TYPE, profile.getIdentity().getRemoteId(), restPath));
    userEntity.setIdentity(RestUtils.getRestUrl(IDENTITIES_TYPE, profile.getIdentity().getId(), restPath));
    userEntity.setUsername(profile.getIdentity().getRemoteId());
    // Kept for backward compatibility with deleted builder method
    userEntity.getDataEntity().put(RestProperties.USER_NAME, profile.getIdentity().getRemoteId());

    boolean isAdmin = getUserACL().isAdministrator(getCurrentUserIdentity());
    boolean isCurrentUser = StringUtils.equals(getCurrentUserName(), profile.getIdentity().getRemoteId());
    boolean canViewProperties = isAdmin || isCurrentUser;
    // the properties the owner hid matter only to a viewer who is neither the
    // owner nor an administrator
    List<Long> hiddenPropertyIds = canViewProperties ? Collections.emptyList()
                                                     : getProfilePropertyService().getHiddenProfilePropertyIds(profile.getIdentity()
                                                                                                                      .getIdentityId());

    if (canViewProperties || isProfilePropertyVisible(Profile.FIRST_NAME)) {
      userEntity.setFirstname((String) profile.getProperty(Profile.FIRST_NAME));
    }
    if (canViewProperties || isProfilePropertyVisible(Profile.LAST_NAME)) {
      userEntity.setLastname((String) profile.getProperty(Profile.LAST_NAME));
    }
    if (canViewProperties || isProfilePropertyVisible(Profile.FULL_NAME)) {
      userEntity.setFullname(profile.getFullName());
    }
    if (canViewProperties || isShownToOtherViewers(Profile.POSITION, hiddenPropertyIds)) {
      userEntity.setPosition(getProfilePropertyValue(profile, Profile.POSITION));
    }
    if (canViewProperties || isShownToOtherViewers(Profile.EMAIL, hiddenPropertyIds)) {
      userEntity.setEmail(profile.getEmail());
    }

    userEntity.setAboutMe((String) profile.getProperty(Profile.ABOUT_ME));
    userEntity.setAvatar(profile.getAvatarUrl());
    userEntity.setBanner(profile.getBannerUrl());
    userEntity.setDefaultAvatar(profile.isDefaultAvatar());
    userEntity.setIsAdmin(isAdmin);
    if (isAdmin) {
      // The source of the users list's connection filter, so that a row and
      // the lists filtered on it never disagree
      boolean neverConnected = profile.getProperty(Profile.LAST_LOGIN_TIME) == null;
      userEntity.setNeverConnected(neverConnected);
      if (profile.getProperty(Profile.ENROLLMENT_DATE) != null) {
        String enrollmentDate = profile.getProperty(Profile.ENROLLMENT_DATE).toString();
        userEntity.setEnrollmentDate(enrollmentDate);
        if (neverConnected) {
          userEntity.setEnrollmentExpired(isEnrollmentExpired(enrollmentDate));
        }
      }
      if (profile.getProperty(Profile.SYNCHRONIZED_DATE) != null) {
        userEntity.setSynchronizedDate((String) profile.getProperty(Profile.SYNCHRONIZED_DATE));
      }
      try {
        OrganizationService organizationService = getOrganizationService();
        User user = organizationService.getUserHandler().findUserByName(userEntity.getUsername(), UserStatus.ANY);
        if (user != null) {
          userEntity.setIsInternal(user.isInternalStore());
          // the super user account can never be deleted nor disabled: the
          // administration UI must not offer those actions for it
          userEntity.setIsSuperUser(StringUtils.equals(getUserACL().getSuperUser(), user.getUserName()));
          if (user.getCreatedDate() != null) {
            userEntity.setCreatedDate(String.valueOf(user.getCreatedDate().getTime()));
          }
          if (user.getLastLoginTime() != null && !user.getCreatedDate().equals(user.getLastLoginTime())) {
            userEntity.setLastLoginTime(String.valueOf(user.getLastLoginTime().getTime()));
          }
        }
      } catch (Exception e) {
        LOG.warn("Error when searching user {}", userEntity.getUsername(), e);
      }
    }
    if (canViewProperties) {
      buildUrlEntities(profile, userEntity);
    } else if (profile.getProperty(Profile.CONTACT_URLS) instanceof List<?> urls
               && isShownToOtherViewers(Profile.CONTACT_URLS, hiddenPropertyIds)) {
      buildUrlEntities(filterShownEntries(Profile.CONTACT_URLS, urls, hiddenPropertyIds), userEntity);
    }
    buildExperienceEntities(profile, userEntity);
    userEntity.setDeleted(profile.getIdentity().isDeleted());
    userEntity.setEnabled(profile.getIdentity().isEnable());
    if (profile.getProperty(Profile.EXTERNAL) != null) {
      userEntity.setIsExternal((String) profile.getProperty(Profile.EXTERNAL));
    } else {
      userEntity.setIsExternal("false");
    }
    userEntity.setAccountKind(LinkProvider.getDisplayedAccountKind(profile));
    if (canViewProperties || isShownToOtherViewers(Profile.COMPANY, hiddenPropertyIds)) {
      userEntity.setCompany((String) profile.getProperty(Profile.COMPANY));
    }
    if (canViewProperties || isShownToOtherViewers(Profile.LOCATION, hiddenPropertyIds)) {
      userEntity.setLocation((String) profile.getProperty(Profile.LOCATION));
    }
    if (canViewProperties || isShownToOtherViewers(Profile.DEPARTMENT, hiddenPropertyIds)) {
      userEntity.setDepartment((String) profile.getProperty(Profile.DEPARTMENT));
    }
    if (canViewProperties || isShownToOtherViewers(Profile.TEAM, hiddenPropertyIds)) {
      userEntity.setTeam((String) profile.getProperty(Profile.TEAM));
    }
    if (canViewProperties || isShownToOtherViewers(Profile.PROFESSION, hiddenPropertyIds)) {
      userEntity.setProfession((String) profile.getProperty(Profile.PROFESSION));
    }
    if (canViewProperties || isShownToOtherViewers(Profile.COUNTRY, hiddenPropertyIds)) {
      userEntity.setCountry((String) profile.getProperty(Profile.COUNTRY));
    }
    if (canViewProperties || isShownToOtherViewers(Profile.CITY, hiddenPropertyIds)) {
      userEntity.setCity((String) profile.getProperty(Profile.CITY));
    }
    if (CollectionUtils.isNotEmpty(groupIds) && groupIds.size() == 1) {
      UserACL userACL = ExoContainerContext.getService(UserACL.class);
      org.exoplatform.services.security.Identity aclIdentity = userACL.getUserIdentity(profile.getIdentity().getRemoteId());
      String groupId = groupIds.getFirst();
      userEntity.setIsManager(userACL.isMemberOf(aclIdentity, MANAGER, groupId));
      userEntity.getDataEntity().put("isRedactor", userACL.isMemberOf(aclIdentity, REDACTOR_MEMBERSHIP, groupId));
      userEntity.getDataEntity().put("isPublisher", userACL.isMemberOf(aclIdentity, PUBLISHER_MEMBERSHIP, groupId));
    }

    if (profile.getIdentity().isDeleted()) {
      anonymizeDeletedUser(userEntity);
    }

    String[] expandArray = StringUtils.split(expand, ",");
    List<String> expandAttributes = expandArray == null ? Collections.emptyList() : Arrays.asList(expandArray);
    if (expandAttributes.contains("connectionsCount")) {
      ListAccess<Identity> connections = getRelationshipManager().getConnections(profile.getIdentity());
      try {
        userEntity.setConnectionsCount(String.valueOf(connections.getSize()));
      } catch (Exception e) {
        LOG.warn("Error while getting connections count of user", e);
      }
    }
    if (expandAttributes.contains("spacesCount")) {
      ListAccess<Space> spaces = getSpaceService().getMemberSpaces(profile.getIdentity().getRemoteId());
      try {
        userEntity.setSpacesCount(String.valueOf(spaces.getSize()));
      } catch (Exception e) {
        LOG.warn("Error while getting spaces count of user", e);
      }
    }
    if (expandAttributes.contains("connectionsInCommonCount")) {
      ConversationState conversationState = ConversationState.getCurrent();
      if (conversationState != null) {
        String currentUser = conversationState.getIdentity().getUserId();
        if (!StringUtils.equals(profile.getIdentity().getRemoteId(), currentUser)) {
          Identity currentUserIdentity = getIdentityManager().getOrCreateIdentity(OrganizationIdentityProvider.NAME, currentUser);
          try {
            userEntity.setConnectionsInCommonCount(String.valueOf(getRelationshipManager().getConnectionsInCommonCount(currentUserIdentity,
                                                                                                                       profile.getIdentity())));
          } catch (Exception e) {
            LOG.warn("Error while getting spaces count of user", e);
          }
        }
      }
    }
    if (expandAttributes.contains("relationshipStatus")) {
      ConversationState conversationState = ConversationState.getCurrent();
      if (conversationState != null) {
        String currentUser = conversationState.getIdentity().getUserId();
        Identity currentUserIdentity = getIdentityManager().getOrCreateIdentity(OrganizationIdentityProvider.NAME, currentUser);
        try {
          Relationship relationship = getRelationshipManager().get(currentUserIdentity, profile.getIdentity());
          if (relationship != null) {
            Type status = relationship.getStatus();
            if (status == Type.PENDING) {
              Type relationshipStatus = StringUtils.equals(relationship.getSender().getRemoteId(), currentUser) ? Type.OUTGOING :
                  Type.INCOMING;
              userEntity.setRelationshipStatus(relationshipStatus.name());
            } else {
              userEntity.setRelationshipStatus(relationship.getStatus().name());
            }
          }
        } catch (Exception e) {
          LOG.warn("Error while getting spaces count of user", e);
        }
      }
    }
    if (expandAttributes.contains(SETTINGS)) {
      userEntity.setProperties(buildProperties(profile, isCurrentUser, isAdmin));
    }
    if (expandAttributes.contains(MANAGER) && profile.getProperty(MANAGER) != null
        && (canViewProperties || isShownToOtherViewers(MANAGER, hiddenPropertyIds))) {
      buildListManagers(userEntity, profile, restPath);
    }
    if (expandAttributes.contains("managedUsersCount")) {
      buildManagedUsersCount(userEntity);
    }

    populateUserCardProperties(profile, userEntity, canViewProperties, hiddenPropertyIds);

    return userEntity;
  }

  private static void populateUserCardProperties(Profile profile,
                                                 ProfileEntity userEntity,
                                                 boolean canViewProperties,
                                                 List<Long> hiddenPropertyIds) {

    org.exoplatform.commons.api.settings.data.Scope userCardScope =
                                                                  new org.exoplatform.commons.api.settings.data.Scope(org.exoplatform.commons.api.settings.data.Scope.GLOBAL.getName(),
                                                                                                                      USER_CARD_SETTINGS);

    SettingValue<?> firstFieldSetting = getSettingService().get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                userCardScope,
                                                                "UserCardFirstFieldSetting");
    SettingValue<?> secondFieldSetting = getSettingService().get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                 userCardScope,
                                                                 "UserCardSecondFieldSetting");
    SettingValue<?> thirdFieldSetting = getSettingService().get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                userCardScope,
                                                                "UserCardThirdFieldSetting");
    SettingValue<?> phoneFieldSetting = settingService.get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                           userCardScope,
                                                           "UserDisplayedPhonePropertySetting");
    SettingValue<?> emailFieldSetting = settingService.get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                           userCardScope,
                                                           "UserDisplayedEmailPropertySetting");

    userEntity.setPrimaryProperty(resolveUserCardProperty(profile,
                                                          firstFieldSetting,
                                                          Profile.POSITION,
                                                          canViewProperties,
                                                          hiddenPropertyIds));
    userEntity.setSecondaryProperty(resolveUserCardProperty(profile,
                                                            secondFieldSetting,
                                                            Profile.TEAM,
                                                            canViewProperties,
                                                            hiddenPropertyIds));
    userEntity.setTertiaryProperty(resolveUserCardProperty(profile,
                                                           thirdFieldSetting,
                                                           Profile.CITY,
                                                           canViewProperties,
                                                           hiddenPropertyIds));

    if (phoneFieldSetting != null) {
      userEntity.setPhoneProperty(resolveUserCardProperty(profile, phoneFieldSetting, null, canViewProperties, hiddenPropertyIds));
    }

    if (emailFieldSetting != null) {
      userEntity.setEmailProperty(resolveUserCardProperty(profile, emailFieldSetting, null, canViewProperties, hiddenPropertyIds));
    }
  }

  /**
   * The value of the property a user card field displays: the property an
   * administrator chose for that field, or its default one. The owner and the
   * administrators always get it; any other viewer gets it only when its setting
   * is visible and the owner did not hide it, and, for a sub-field, when the
   * same holds for its parent. A property that holds several values gives such
   * a viewer the entries of the sub-fields shown to them only.
   */
  private static String resolveUserCardProperty(Profile profile,
                                                SettingValue<?> setting,
                                                String defaultProperty,
                                                boolean canViewProperties,
                                                List<Long> hiddenPropertyIds) {
    String propertyName = setting == null ? defaultProperty : String.valueOf(setting.getValue());
    if (propertyName == null) {
      return "";
    }
    if (!canViewProperties && !isShownToOtherViewers(propertyName, hiddenPropertyIds)) {
      return "";
    }
    String value = !canViewProperties && profile.getProperty(propertyName) instanceof List<?> entries
        ? getShownEntries(propertyName, entries, hiddenPropertyIds)
        : getProfilePropertyValue(profile, propertyName);
    return StringUtils.isNotBlank(value) ? value : "";
  }

  /**
   * @return the entries of a list value that a viewer who is neither the owner
   *         nor an administrator gets, as the text of a list: the ones of no
   *         sub-field, and the ones of the sub-fields shown to them; null when
   *         none
   */
  private static String getShownEntries(String propertyName, List<?> entries, List<Long> hiddenPropertyIds) {
    List<?> shownEntries = filterShownEntries(propertyName, entries, hiddenPropertyIds);
    return shownEntries.isEmpty() ? null : shownEntries.toString();
  }

  private static List<?> filterShownEntries(String propertyName, List<?> entries, List<Long> hiddenPropertyIds) {
    List<ProfilePropertySetting> settings = getProfilePropertyService().getPropertySettings();
    return entries.stream()
                  .filter(entry -> isShownEntry(settings, propertyName, entry, hiddenPropertyIds))
                  .toList();
  }

  /**
   * An entry names its sub-field by its key, with or without the parent's prefix
   */
  private static boolean isShownEntry(List<ProfilePropertySetting> settings,
                                      String propertyName,
                                      Object entry,
                                      List<Long> hiddenPropertyIds) {
    if (!(entry instanceof Map<?, ?> values) || !(values.get("key") instanceof String key) || key.isEmpty()) {
      return true;
    }
    ProfilePropertySetting setting = findSetting(settings, propertyName + "." + key);
    if (setting == null) {
      setting = findSetting(settings, key);
    }
    return setting == null || isShownToOtherViewers(setting.getPropertyName(), hiddenPropertyIds);
  }

  /**
   * The rule a viewer who is neither the owner nor an administrator is held to
   * for an e-mail address: the platform displays e-mail addresses (the e-mail
   * property is active and visible) and the user did not hide theirs.
   *
   * @param ownerIdentityId identity id of the user owning the address
   * @return true when that address may be given to such a viewer
   */
  public static boolean isEmailShown(long ownerIdentityId) {
    return getProfilePropertyService().isPropertyShown(ownerIdentityId, Profile.EMAIL);
  }

  /**
   * The position of a user as the current user is given it: the user themself and
   * the administrators always get it, any other viewer only when
   * {@link ProfilePropertyService#isPropertyShown(long, String)} says so. A
   * platform with no position property gives it to every viewer.
   *
   * @param identity the identity of the user owning the position
   * @return the position, null when the user has none or when the current user
   *         may not get it
   */
  public static String getPositionForCurrentUser(Identity identity) {
    String position = identity.getProfile().getPosition();
    if (StringUtils.isBlank(position)
        || StringUtils.equals(getCurrentUserName(), identity.getRemoteId())
        || (ConversationState.getCurrent() != null && getUserACL().isAdministrator(getCurrentUserIdentity()))
        || getProfilePropertyService().getProfileSettingByName(Profile.POSITION) == null
        || getProfilePropertyService().isPropertyShown(Long.parseLong(identity.getId()), Profile.POSITION)) {
      return position;
    }
    return null;
  }

  /**
   * @param propertySetting a profile property setting
   * @return true when the property is visible and, for the e-mail property,
   *         active as well, the platform displaying e-mail addresses only then
   */
  private static boolean isShownToOtherViewers(ProfilePropertySetting propertySetting) {
    return propertySetting.isVisible()
           && (!Profile.EMAIL.equals(propertySetting.getPropertyName()) || propertySetting.isActive());
  }

  /**
   * @param propertyName the name of a profile property
   * @param hiddenPropertyIds the ids of the properties its owner hid, read once
   *          for the whole profile
   * @return what {@link ProfilePropertyService#isPropertyShown(long, String)}
   *         answers for that property
   */
  private static boolean isShownToOtherViewers(String propertyName, List<Long> hiddenPropertyIds) {
    ProfilePropertySetting propertySetting = getProfilePropertyService().getProfileSettingByName(propertyName);
    if (propertySetting == null || !isShownToOtherViewers(propertySetting)
        || hiddenPropertyIds.contains(propertySetting.getId())) {
      return false;
    }
    // a sub-field follows its parent
    Long parentId = propertySetting.getParentId();
    if (parentId == null || parentId == 0) {
      return true;
    }
    ProfilePropertySetting parent = getProfilePropertyService().getProfileSettingById(parentId);
    return !hiddenPropertyIds.contains(parentId) && (parent == null || isShownToOtherViewers(parent));
  }

  static String getProfilePropertyValue(Profile profile, String propertyName) {
    ProfilePropertySetting propertySetting = getProfilePropertyService().getProfileSettingByName(propertyName);
    String profilePropertyValue;
    if (profile.getProperty(propertyName) instanceof List) {
      profilePropertyValue = profile.getProperty(propertyName).toString();
    } else {
      profilePropertyValue = (String) profile.getProperty(propertyName);
    }
    Long optionId = getDropdownOptionId(propertySetting, profilePropertyValue);
    return optionId == null ? profilePropertyValue
                            : getTranslationService().getTranslationLabelOrDefault(PROFILE_PROPERTY_OBJECT_TYPE,
                                                                                   optionId,
                                                                                   PROFILE_PROPERTY_FIELD_NAME,
                                                                                   LocaleContextInfoUtils.getUserLocale(getCurrentUserName()));
  }

  /**
   * A dropdown property holds an option id, or the free text a user typed
   * before the property became a dropdown: turning the switch on rewrites no
   * stored value. The value is an option id only when it is one of this
   * property's own options.
   */
  private static Long getDropdownOptionId(ProfilePropertySetting propertySetting, String value) {
    if (propertySetting == null || !propertySetting.isDropdownList() || !StringUtils.isNumeric(value)
        || CollectionUtils.isEmpty(propertySetting.getPropertyOptions())) {
      return null;
    }
    long optionId;
    try {
      optionId = Long.parseLong(value);
    } catch (NumberFormatException e) {
      return null;
    }
    return propertySetting.getPropertyOptions()
                          .stream()
                          .anyMatch(option -> option.getId() != null && option.getId() == optionId) ? optionId : null;
  }

  private static void buildManagedUsersCount(ProfileEntity userEntity) {
    ProfileFilter filter = new ProfileFilter();
    filter.setEnabled(true);
    filter.setUserType("internal");
    filter.setWildcardSearch(false);
    filter.setProfileSettings(Map.of(MANAGER, userEntity.getUsername()));
    ListAccess<Identity> managedUsers = getIdentityManager().getIdentitiesByProfileFilter(OrganizationIdentityProvider.NAME,
                                                                                          filter,
                                                                                          true);
    try {
      userEntity.setManagedUsersCount(managedUsers.getSize());
    } catch (Exception e) {
      LOG.error("Error while building managed users count for user: {}", userEntity.getUsername(), e);
    }
  }

  @SuppressWarnings("unchecked")
  private static void buildListManagers(ProfileEntity userEntity, Profile profile, String restPath) {
    List<DataEntity> managers = new ArrayList<>();
    getManagerIdentities(profile, getIdentityManager()).forEach(identity -> {
      ProfileEntity manager = buildEntityProfile(identity.getProfile(), restPath, SETTINGS);
      buildManagedUsersCount(manager);
      managers.add(manager.getDataEntity());
    });
    userEntity.setManagers(managers);
  }

  /**
   * The identities of the managers that a profile holds
   */
  @SuppressWarnings("unchecked")
  public static List<Identity> getManagerIdentities(Profile profile, IdentityManager identityManager) {
    List<Map<String, String>> userNames = new ArrayList<>();
    if (profile.getProperty(MANAGER) instanceof List<?>) {
      userNames = (List<Map<String, String>>) profile.getProperty(MANAGER);
    } else {
      // In case of AD, the manager is a single value property
      Map<String, String> value = new HashMap<>();
      value.put(VALUE, (String) profile.getProperty(MANAGER));
      userNames.add(value);
    }
    return userNames.stream()
                    .map(property -> identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, property.get(VALUE)))
                    .filter(Objects::nonNull)
                    .toList();
  }

  /**
   * The cache times of the managers that the answer on a user or an identity
   * embeds, for the entity tag of that answer: a change of one of them changes
   * the tag
   */
  public static List<Long> getEmbeddedManagersCacheTimes(Identity identity, String expand, IdentityManager identityManager) {
    if (identity.isSpace()
        || !ArrayUtils.contains(StringUtils.split(expand, ","), MANAGER)
        || identity.getProfile().getProperty(MANAGER) == null) {
      return Collections.emptyList();
    }
    return getManagerIdentities(identity.getProfile(), identityManager).stream().map(Identity::getCacheTime).toList();
  }

  private static ProfilePropertyService getProfilePropertyService() {
    if (profilePropertyService == null) {
      profilePropertyService = CommonsUtils.getService(ProfilePropertyService.class);
    }
    return profilePropertyService;
  }

  public static List<ProfilePropertySettingEntity> buildProperties(Profile profile, boolean isCurrentUser, boolean isAdmin) {
    ProfilePropertyService profilePropertyService = getProfilePropertyService();
    List<Long> hiddenProfileProperties = profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(profile.getIdentity()
                                                                                                                  .getId()));

    Map<Long, ProfilePropertySettingEntity> properties = new HashMap<>();
    List<ProfilePropertySetting> allSettings = profilePropertyService.getPropertySettings();
    List<ProfilePropertySetting> settings = allSettings.stream()
                                                                  .filter(prop -> isAdmin
                                                                                  || (isCurrentUser
                                                                                      && (prop.isEditable() || prop.isVisible()))
                                                                                  || isShownToOtherViewers(prop))
                                                                  .toList();
    List<ProfilePropertySetting> subProperties = new ArrayList<>();
    List<Long> parents = new ArrayList<>();
    boolean internal = false;
    try {
      OrganizationService organizationService = getOrganizationService();
      User user = organizationService.getUserHandler().findUserByName(profile.getIdentity().getRemoteId(), UserStatus.ANY);
      if (user != null) {
        internal = user.isInternalStore();
      }
    } catch (Exception e) {
      LOG.warn("Error when getting user {}", profile.getIdentity().getRemoteId(), e);
    }
    for (ProfilePropertySetting property : settings) {
      if (property.getParentId() != null && property.getParentId() != 0L) {
        subProperties.add(property);
      } else {
        ProfilePropertySettingEntity profilePropertySettingEntity = buildEntityProfilePropertySetting(property,
                                                                                                      profilePropertyService,
                                                                                                      ProfilePropertyService.LABELS_OBJECT_TYPE);
        boolean isHidden = hiddenProfileProperties.contains(profilePropertySettingEntity.getId());
        if (isHidden && !isCurrentUser && !isAdmin) {
          continue;
        }
        profilePropertySettingEntity.setHidden(isHidden);
        if (profile.getProperty(property.getPropertyName()) != null) {
          if (profile.getProperty(property.getPropertyName()) instanceof String propertyValue) {
            if (StringUtils.isNotEmpty(propertyValue)) {
              if (!profilePropertySettingEntity.isMultiValued()) {
                profilePropertySettingEntity.setValue(propertyValue);
              } else {
                List<ProfilePropertySettingEntity> children = new ArrayList<>();
                String[] childrenValues = StringUtils.split(propertyValue, ',');
                for (String value : childrenValues) {
                  ProfilePropertySettingEntity subProfilePropertySettingEntity = new ProfilePropertySettingEntity();
                  subProfilePropertySettingEntity.setValue(value);
                  children.add(subProfilePropertySettingEntity);
                }
                profilePropertySettingEntity.setChildren(children);
              }
            }
          } else {
            List<Map<String, String>> multiValues = (List<Map<String, String>>) profile.getProperty(property.getPropertyName());
            if (!multiValues.isEmpty()) {
              List<ProfilePropertySettingEntity> children = new ArrayList<>();
              for (Map<String, String> subProperty : multiValues) {
                if (StringUtils.isNotEmpty(subProperty.get("value"))) {
                  ProfilePropertySettingEntity subProfilePropertySettingEntity = new ProfilePropertySettingEntity();
                  if (StringUtils.isNotEmpty(subProperty.get("key"))) {
                    ProfilePropertySetting propertySetting = findSetting(allSettings,
                                                                         property.getPropertyName() + "." + subProperty.get("key"));
                    if (propertySetting == null) {
                      propertySetting = findSetting(allSettings, subProperty.get("key"));
                    }
                    if (propertySetting != null) {
                      subProfilePropertySettingEntity =
                                                      buildEntityProfilePropertySetting(propertySetting,
                                                                                        profilePropertyService,
                                                                                        ProfilePropertyService.LABELS_OBJECT_TYPE);
                      isHidden = hiddenProfileProperties.contains(profilePropertySettingEntity.getId())
                          || hiddenProfileProperties.contains(subProfilePropertySettingEntity.getId());
                      if ((isHidden || !propertySetting.isVisible()) && !isCurrentUser && !isAdmin) {
                        continue;
                      }
                      subProfilePropertySettingEntity.setHidden(hiddenProfileProperties.contains(subProfilePropertySettingEntity.getId()));
                    } else {
                      subProfilePropertySettingEntity.setPropertyName(subProperty.get("key"));
                    }
                  }
                  subProfilePropertySettingEntity.setValue(subProperty.get("value"));
                  children.add(subProfilePropertySettingEntity);
                }
              }
              profilePropertySettingEntity.setChildren(children);
              parents.add(profilePropertySettingEntity.getId());
            }
          }
        }
        profilePropertySettingEntity.setInternal(internal);
        properties.put(profilePropertySettingEntity.getId(), profilePropertySettingEntity);
      }
    }
    for (ProfilePropertySetting property : subProperties) {
      if (!isCurrentUser && !isAdmin
          && (hiddenProfileProperties.contains(property.getId())
              || hiddenProfileProperties.contains(property.getParentId()))) {
        continue;
      }
      if (!parents.contains(property.getParentId())) {
        ProfilePropertySettingEntity profilePropertySettingEntity =
                                                                  buildEntityProfilePropertySetting(property,
                                                                                                    profilePropertyService,
                                                                                                    ProfilePropertyService.LABELS_OBJECT_TYPE);
        profilePropertySettingEntity.setValue((String) profile.getProperty(property.getPropertyName()));
        profilePropertySettingEntity.setInternal(internal);
        ProfilePropertySettingEntity parentProperty = properties.get(property.getParentId());
        if (parentProperty != null) {
          List<ProfilePropertySettingEntity> children = parentProperty.getChildren();
          if (children != null) {
            children.add(profilePropertySettingEntity);
            parentProperty.setChildren(children);
            properties.put(parentProperty.getId(), parentProperty);
          }
        }
      } else {
        ProfilePropertySettingEntity parent = properties.get(property.getParentId());
        ProfilePropertySettingEntity profilePropertySettingEntity =
                                                                  parent.getChildren()
                                                                        .stream()
                                                                        .filter(child -> property.getPropertyName()
                                                                                                 .equals(child.getPropertyName()))
                                                                        .findAny()
                                                                        .orElse(null);
        if (profilePropertySettingEntity == null && parent != null) {
          profilePropertySettingEntity = buildEntityProfilePropertySetting(property,
                                                                           profilePropertyService,
                                                                           ProfilePropertyService.LABELS_OBJECT_TYPE);
          profilePropertySettingEntity.setValue((String) profile.getProperty(property.getPropertyName()));
          profilePropertySettingEntity.setInternal(internal);
          List<ProfilePropertySettingEntity> children = parent.getChildren();
          children.add(profilePropertySettingEntity);
          parent.setChildren(children);
          properties.put(parent.getId(), parent);
        }
      }
    }
    return new ArrayList<>(properties.values());
  }

  /**
   * Looks a setting up among the stored settings: a by-name lookup would
   * cache a miss for every stored child key that is no setting
   */
  private static ProfilePropertySetting findSetting(List<ProfilePropertySetting> settings, String name) {
    return settings == null ? null
                            : settings.stream()
                                      .filter(setting -> StringUtils.equals(setting.getPropertyName(), name))
                                      .findFirst()
                                      .orElse(null);
  }

  public static void buildUrlEntities(Profile profile, ProfileEntity userEntity) {
    buildUrlEntities((List<?>) profile.getProperty(Profile.CONTACT_URLS), userEntity);
  }

  private static void buildUrlEntities(List<?> urls, ProfileEntity userEntity) {
    if (urls != null && !urls.isEmpty()) {
      List<URLEntity> urlEntities = new ArrayList<>();
      for (Object url : urls) {
        urlEntities.add(new URLEntity((String) ((Map<?, ?>) url).get("value")));
      }
      userEntity.setUrls(urlEntities);
    }
  }

  public static void buildExperienceEntities(Profile profile, ProfileEntity userEntity) {
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> experiences = (List<Map<String, Object>>) profile.getProperty(Profile.EXPERIENCES);
    if (experiences != null && !experiences.isEmpty()) {
      List<ExperienceEntity> experienceEntities = new ArrayList<>();
      for (Map<String, Object> experience : experiences) {
        String id = (String) experience.get(Profile.EXPERIENCES_ID);
        String company = (String) experience.get(Profile.EXPERIENCES_COMPANY);
        String description = (String) experience.get(Profile.EXPERIENCES_DESCRIPTION);
        String position = (String) experience.get(Profile.EXPERIENCES_POSITION);
        String skills = (String) experience.get(Profile.EXPERIENCES_SKILLS);
        Boolean isCurrent = (Boolean) experience.get(Profile.EXPERIENCES_IS_CURRENT);
        String startDate = (String) experience.get(Profile.EXPERIENCES_START_DATE);
        String endDate = (String) experience.get(Profile.EXPERIENCES_END_DATE);
        if ((isCurrent == null || !isCurrent.booleanValue()) && StringUtils.isBlank(endDate)) {
          isCurrent = true;
        }
        experienceEntities.add(new ExperienceEntity(id, company, description, position, skills, isCurrent, startDate, endDate));
      }
      userEntity.setExperiences(experienceEntities);
    }
  }

  public static ProfileEntity buildEntityProfile(String userName, String restPath, String expand) {
    IdentityManager identityManager = getIdentityManager();
    Identity userIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, userName);
    return buildEntityProfile(userIdentity.getProfile(), restPath, expand);
  }

  public static List<DataEntity> buildEntityProfiles(String[] userNames, String restPath, String expand) {
    if (userNames == null || userNames.length == 0) {
      return new ArrayList<>();
    }
    List<DataEntity> userEntities = new ArrayList<>();
    for (int i = 0; i < userNames.length; i++) {
      userEntities.add(buildEntityProfile(userNames[i], restPath, expand).getDataEntity());
    }
    return userEntities;
  }

  /**
   * Builds the REST entities of users listed for a space, asking once which of
   * them a group brought into it.
   *
   * @param space the space the users are listed for
   * @param identities the identities of the listed users
   * @param restPath the REST path the entity links are built from
   * @param expand the comma-separated fields to expand
   * @return the profile entities, in the order of the identities
   */
  public static List<DataEntity> buildEntityProfiles(Space space, Identity[] identities, String restPath, String expand) {
    Predicate<String> groupBound = getGroupBoundPredicate(space,
                                                          Arrays.stream(identities).map(Identity::getRemoteId).toList(),
                                                          expand);
    return Arrays.stream(identities)
                 .map(identity -> buildEntityProfile(space, identity.getProfile(), restPath, expand, groupBound).getDataEntity())
                 .toList();
  }

  public static CollectionEntity buildEntityFromSpaces(List<Space> spaces,
                                                       String username,
                                                       int offset,
                                                       int limit,
                                                       String expand,
                                                       UriInfo uriInfo) {
    Map<Long, Long> unreadItemsPerSpace = buildSpacesUnread(username, expand);
    List<DataEntity> spaceInfos = spaces.stream()
                                        .map(space -> {
                                          SpaceEntity spaceInfo = buildEntityFromSpace(space, username, uriInfo.getPath(), expand);
                                          DataEntity dataEntity = spaceInfo.getDataEntity();
                                          if (unreadItemsPerSpace.containsKey(space.getSpaceId())) {
                                            dataEntity.put(RestProperties.UNREAD, unreadItemsPerSpace.get(space.getSpaceId()));
                                          }
                                          return dataEntity;
                                        })
                                        .toList();
    CollectionEntity collectionSpace = new CollectionEntity(spaceInfos, SPACES_TYPE, offset, limit);
    if (MapUtils.isNotEmpty(unreadItemsPerSpace)) {
      collectionSpace.setUnreadPerSpace(unreadItemsPerSpace.entrySet()
                                                           .stream()
                                                           .collect(Collectors.toMap(e -> e.getKey().toString(),
                                                                                     Entry::getValue)));
    }
    return collectionSpace;
  }

  /**
   * Get a hash map from a space in order to build a json object for the rest
   * service
   *
   * @param space the provided space
   * @param userId the user's remote id
   * @param restPath base REST path
   * @param expand which fields to expand from space
   * @return a hash map
   */
  public static SpaceEntity buildEntityFromSpace(Space space, String userId, String restPath, String expand) {
    SpaceEntity spaceEntity = new SpaceEntity(space.getId());
    SpaceService spaceService = getSpaceService();
    setPublicSiteDetails(spaceEntity, space);
    populateGeneralFields(spaceEntity, space);
    if (StringUtils.isNotBlank(space.getId()) && StringUtils.isBlank(userId)) {
      Identity currentUserIdentity = RestUtils.getCurrentUserIdentity();
      spaceEntity.setIsMember(spaceService.isMember(space, currentUserIdentity.getRemoteId()));
    }
    if (getUserACL().isAnonymousUser(userId)) {
      return spaceEntity;
    }
    boolean canEdit = spaceService.canManageSpace(space, userId);
    if (StringUtils.isNotBlank(userId)) {
      IdentityManager identityManager = getIdentityManager();
      GroupSpaceBindingService groupSpaceBindingService = CommonsUtils.getService(GroupSpaceBindingService.class);
      if (spaceService.canViewSpace(space, userId)) {
        spaceEntity.setHref(RestUtils.getRestUrl(SPACES_TYPE, space.getId(), restPath));
        Identity spaceIdentity = identityManager.getOrCreateIdentity(SpaceIdentityProvider.NAME, space.getPrettyName());

        List<String> expandFields;
        if (StringUtils.isBlank(expand)) {
          expandFields = Collections.emptyList();
        } else {
          expandFields = Arrays.asList(expand.split(","));
        }

        LinkEntity identity;
        if (expandFields.contains(RestProperties.IDENTITY)) {
          identity = new LinkEntity(buildEntityIdentity(spaceIdentity, restPath, null));
        } else {
          identity = new LinkEntity(RestUtils.getRestUrl(IDENTITIES_TYPE, spaceIdentity.getId(), restPath));
        }
        spaceEntity.setIdentity(identity);
        spaceEntity.setIdentityId(spaceIdentity.getId());

        if (expandFields.contains(RestProperties.GROUP_BINDING)
            && spaceService.canViewSpace(space, userId)) {
          spaceEntity.setTotalBoundUsers(groupSpaceBindingService.countBoundUsers(space.getId()));
          boolean hasBindings = groupSpaceBindingService.isBoundSpace(space.getId());
          spaceEntity.setHasBindings(hasBindings);
          if (hasBindings) {
            spaceEntity.setIsUserBound(groupSpaceBindingService.countUserBindings(space.getId(), userId) > 0);
          }
        }

        LinkEntity managers;
        if (expandFields.contains(RestProperties.MANAGERS)) {
          managers = new LinkEntity(buildEntityProfiles(space.getManagers(), restPath, expand));
        } else {
          managers = new LinkEntity(Util.getMembersSpaceRestUrl(space.getId(), MANAGER, restPath));
        }
        spaceEntity.setManagers(managers);

        LinkEntity redactors;
        if (expandFields.contains(RestProperties.REDACTORS)) {
          redactors = new LinkEntity(buildEntityProfiles(space.getRedactors(), restPath, expand));
        } else {
          redactors = new LinkEntity(Util.getMembersSpaceRestUrl(space.getId(), REDACTOR_MEMBERSHIP, restPath));
        }
        spaceEntity.setRedactors(redactors);

        LinkEntity publishers;
        if (expandFields.contains(RestProperties.PUBLISHERS)) {
          publishers = new LinkEntity(buildEntityProfiles(space.getPublishers(), restPath, expand));
        } else {
          publishers = new LinkEntity(Util.getMembersSpaceRestUrl(space.getId(), PUBLISHER_MEMBERSHIP, restPath));
        }
        spaceEntity.setPublishers(publishers);

        LinkEntity members;
        if (expandFields.contains(RestProperties.MEMBERS)) {
          members = new LinkEntity(buildEntityProfiles(space.getMembers(), restPath, expand));
        } else {
          members = new LinkEntity(Util.getMembersSpaceRestUrl(space.getId(), null, restPath));
        }
        spaceEntity.setMembers(members);

        if (RestProperties.MEMBERS_COUNT.equals(expand)) {
          spaceEntity.setMembersCount(space.getMembers().length);
        }

        if (expandFields.contains(RestProperties.PENDING)) {
          LinkEntity pending = new LinkEntity(buildEntityProfiles(space.getPendingUsers(), restPath, expand));
          spaceEntity.setPending(pending);
        }

        if (expandFields.contains(RestProperties.FAVORITE)) {
          Identity userIdentity = identityManager.getOrCreateUserIdentity(userId);
          FavoriteService favoriteService = ExoContainerContext.getService(FavoriteService.class);
          boolean isFavorite = favoriteService.isFavorite(new Favorite(Space.DEFAULT_SPACE_METADATA_OBJECT_TYPE,
                                                                       space.getId(),
                                                                       null,
                                                                       Long.parseLong(userIdentity.getId())));
          spaceEntity.setIsFavorite(String.valueOf(isFavorite));
        }

        if (expandFields.contains(RestProperties.MUTED)) {
          UserSettingService userSettingService = ExoContainerContext.getService(UserSettingService.class);
          UserSetting userSetting = userSettingService.get(userId);
          spaceEntity.setIsMuted(String.valueOf(userSetting.isSpaceMuted(Long.parseLong(space.getId()))));
        }

        if (expandFields.contains(RestProperties.NAVIGATIONS_PERMISSION)) {
          UserPortalConfigService service =
                                          ExoContainerContext.getService(UserPortalConfigService.class);
          PortalConfig sitePortalConfig =
                                        service.getDataStorage().getPortalConfig(new SiteKey(SiteType.GROUP, space.getGroupId()));
          spaceEntity.setCanEditNavigations(service.getUserACL().hasAccessPermission(sitePortalConfig, getCurrentUserIdentity()));
        }
      }
      boolean isManager = spaceService.isManager(space, userId);
      spaceEntity.setIsPending(spaceService.isPendingUser(space, userId));
      spaceEntity.setIsInvited(spaceService.isInvitedUser(space, userId));
      spaceEntity.setIsMember(spaceService.isMember(space, userId));
      if (space.getParentSpaceId() != null
          && space.getParentSpaceId() > 0
          && StringUtils.equals(userId, getCurrentUserName())) {
        spaceEntity.setCanJoinSubspace(spaceService.canJoinSubspace(space, userId));
      }
      spaceEntity.setCanEdit(canEdit);
      spaceEntity.setCanDelete(spaceService.canDeleteSpace(space, userId));
      spaceEntity.setCanManagePublicSite(spaceService.canManageSpacePublicSite(space, userId));
      spaceEntity.setCanRedactOnSpace(spaceService.canRedactOnSpace(space, getCurrentUserIdentity()));
      spaceEntity.setIsManager(isManager);
      spaceEntity.setIsRedactor(spaceService.isRedactor(space, userId));
      spaceEntity.setIsPublisher(spaceService.isPublisher(space, userId));
    }

    PortalConfig portalConfig = getLayoutService().getPortalConfig(new SiteKey(PortalConfig.GROUP_TYPE, space.getGroupId()));
    if (portalConfig != null) {
      spaceEntity.setSiteId((portalConfig.getStorageId().split("_"))[1]);
    }
    spaceEntity.setManagersCount(space.getManagers() == null ? 0 : countUsers(space.getManagers()));
    spaceEntity.setRedactorsCount(space.getRedactors() == null ? 0 : countUsers(space.getRedactors()));
    spaceEntity.setPublishersCount(space.getPublishers() == null ? 0 : countUsers(space.getPublishers()));
    if (canEdit) {
      spaceEntity.setPendingUsersCount(space.getPendingUsers() == null ? 0 : countUsers(space.getPendingUsers()));
      spaceEntity.setInvitedUsersCount(space.getInvitedUsers() == null ? 0 : countUsers(space.getInvitedUsers()));
    }
    spaceEntity.setParentSpaceId(space.getParentSpaceId());
    spaceEntity.setIsParentSpace(isParentSpace(space));
    buildSpaceExtendedProperties(space, spaceEntity, expand);

    return spaceEntity;
  }

  @SneakyThrows
  public static void buildSpaceUnread(SpaceEntity spaceEntity, String username, String expand) {
    if (StringUtils.isNotBlank(expand) && Arrays.asList(StringUtils.split(expand, ",")).contains(RestProperties.UNREAD)) {
      SpaceWebNotificationService spaceWebNotificationService = ExoContainerContext.getService(SpaceWebNotificationService.class);
      long unreadBadge = spaceWebNotificationService.countUnreadActivitiesBySpace(username, Long.parseLong(spaceEntity.getId()));
      if (unreadBadge > 0) {
        spaceEntity.getDataEntity().put(RestProperties.UNREAD, unreadBadge);
      }
    }
  }

  public static void buildSpaceExtendedProperties(Space space, SpaceEntity spaceEntity, String expand) {
    if (StringUtils.isNotBlank(expand)
        && (Arrays.asList(StringUtils.split(expand, ",")).contains(RestProperties.EXTENDED_PROPERTIES)
        || Arrays.asList(StringUtils.split(expand, ",")).contains(RestProperties.ALL))) {
      if(space != null && space.getExtendedProperties() != null && !space.getExtendedProperties().isEmpty()) {
        spaceEntity.getDataEntity().put(RestProperties.EXTENDED_PROPERTIES, space.getExtendedProperties());
      }
    }
  }

  public static List<DataEntity> buildSpaceMemberships(SpaceService spaceService,
                                                       List<Space> spaces,
                                                       String userId,
                                                       MembershipType membershipType,
                                                       int offset,
                                                       String path,
                                                       String expand) {
    if (StringUtils.isNotBlank(userId)) {
      return spaces.stream()
                   .map(space -> buildSpaceMembership(spaceService,
                                                      space,
                                                      userId,
                                                      membershipType,
                                                      path,
                                                      expand,
                                                      getGroupBoundPredicate(space)))
                   .skip(offset)
                   .filter(Objects::nonNull)
                   .toList();
    } else {
      return spaces.stream()
                   .map(space -> buildSpaceMemberships(space,
                                                       membershipType,
                                                       path,
                                                       expand))
                   .filter(CollectionUtils::isNotEmpty)
                   .flatMap(List::stream)
                   .skip(offset)
                   .toList();
    }
  }

  public static List<DataEntity> buildSpaceMemberships(SpaceService spaceService,
                                                       Space space,
                                                       List<Identity> identities,
                                                       MembershipType membershipType,
                                                       UriInfo uriInfo,
                                                       String expand) {
    List<String> usernames = identities.stream()
                                       .filter(Objects::nonNull)
                                       .filter(Identity::isUser)
                                       .map(Identity::getRemoteId)
                                       .toList();
    Predicate<String> groupBound = getMembershipGroupBoundPredicate(space, usernames, expand);
    return usernames.stream()
                    .map(username -> buildSpaceMembership(spaceService,
                                                          space,
                                                          username,
                                                          membershipType,
                                                          uriInfo.getPath(),
                                                          expand,
                                                          groupBound))
                    .toList();
  }

  private static DataEntity buildSpaceMembership(SpaceService spaceService,
                                                 Space space,
                                                 String userId,
                                                 MembershipType membershipType,
                                                 String restPath,
                                                 String expand,
                                                 Predicate<String> groupBound) {
    if (SpaceUtils.DISABLED.equals(membershipType.getRole()) ||
            getMembershipTypePredicate(spaceService, membershipType).test(space, userId)) {
      return buildSpaceMembershipEntity(space,
                                        userId,
                                        membershipType.getRole(),
                                        restPath,
                                        expand,
                                        groupBound);
    } else {
      return null; // NOSONAR
    }
  }

  private static List<DataEntity> buildSpaceMemberships(Space space,
                                                        MembershipType membershipType,
                                                        String restPath,
                                                        String expand) {
    String[] usernames = getUsersSupplier(space, membershipType).get();
    Predicate<String> groupBound = getMembershipGroupBoundPredicate(space, Arrays.asList(usernames), expand);
    return Arrays.stream(usernames)
                 .map(user -> buildSpaceMembershipEntity(space,
                                                         user,
                                                         membershipType.getRole(),
                                                         restPath,
                                                         expand,
                                                         groupBound))
                 .toList();
  }

  private static DataEntity buildSpaceMembershipEntity(Space space,
                                                       String user,
                                                       String role,
                                                       String restPath,
                                                       String expand,
                                                       Predicate<String> groupBound) {
    SpaceMembershipEntity membershipEntity = buildEntityFromSpaceMembership(space, user, role, restPath, expand, groupBound);
    return membershipEntity.getDataEntity();
  }

  private static Supplier<String[]> getUsersSupplier(Space space, MembershipType membershipType) {
    return switch (membershipType) {
    case MEMBER, APPROVED:
      yield space::getMembers;
    case MANAGER:
      yield space::getManagers;
    case PUBLISHER:
      yield space::getPublishers;
    case REDACTOR:
      yield space::getRedactors;
    case INVITED:
      yield space::getInvitedUsers;
    case PENDING:
      yield space::getPendingUsers;
    default:
      throw new IllegalArgumentException("Unexpected value: " + membershipType);
    };

  }

  private static BiPredicate<Space, String> getMembershipTypePredicate(SpaceService spaceService, MembershipType membershipType) {
    return switch (membershipType) {
    case MEMBER, APPROVED:
      yield spaceService::isMember;
    case MANAGER:
      yield spaceService::isManager;
    case PUBLISHER:
      yield spaceService::isPublisher;
    case REDACTOR:
      yield spaceService::isRedactor;
    case INVITED:
      yield spaceService::isInvitedUser;
    case PENDING:
      yield spaceService::isPendingUser;
    default:
      throw new IllegalArgumentException("Unexpected value: " + membershipType);
    };
  }

  /**
   * Get a hash map from a space in order to build a json object for the rest
   * service
   *
   * @param space the provided space
   * @param username the user's remote id
   * @param type membership type
   * @param restPath base REST path
   * @param expand which fields to expand from space
   * @return a hash map
   */
  public static SpaceMembershipEntity buildEntityFromSpaceMembership(Space space,
                                                                     String username,
                                                                     String type,
                                                                     String restPath,
                                                                     String expand) {
    return buildEntityFromSpaceMembership(space, username, type, restPath, expand, getGroupBoundPredicate(space));
  }

  private static SpaceMembershipEntity buildEntityFromSpaceMembership(Space space,
                                                                      String username,
                                                                      String type,
                                                                      String restPath,
                                                                      String expand,
                                                                      Predicate<String> groupBound) {
    updateCachedEtagValue(getEtagValue(type));

    String id = space.getPrettyName() + ":" + username + ":" + type;
    SpaceMembershipEntity spaceMembership = new SpaceMembershipEntity(id);
    spaceMembership.setHref(RestUtils.getRestUrl(SPACES_MEMBERSHIP_TYPE, id, restPath));

    List<String> expandFields;
    if (StringUtils.isBlank(expand)) {
      expandFields = Collections.emptyList();
    } else {
      expandFields = Arrays.asList(expand.split(","));
    }

    LinkEntity userEntity;
    if (expandFields.contains(USERS_TYPE)) {
      Identity identity = getIdentityManager().getOrCreateUserIdentity(username);
      Profile profile = identity == null ? null : identity.getProfile();
      userEntity = profile == null ? null
                                   : new LinkEntity(buildEntityProfile(space, profile, restPath, expand, groupBound));
    } else {
      userEntity = new LinkEntity(RestUtils.getRestUrl(USERS_TYPE, username, restPath));
    }
    spaceMembership.setDataUser(userEntity);
    spaceMembership.setUsername(username);

    if (expandFields.contains(CREATED_DATE)) {
      Instant createdDate = getSpaceService().getSpaceMembershipDate(Long.parseLong(space.getId()), username);
      if (createdDate != null && getSpaceService().canManageSpace(space, getCurrentUserName())) {
        spaceMembership.getDataEntity().put(CREATED_DATE, createdDate.toEpochMilli());
      }
    }

    LinkEntity spaceEntity;
    if (expandFields.contains(SPACES_TYPE)) {
      spaceEntity = new LinkEntity(buildEntityFromSpace(space, username, restPath, expand));
    } else {
      spaceEntity = new LinkEntity(RestUtils.getRestUrl(SPACES_TYPE, space.getId(), restPath));
    }
    spaceMembership.setDataSpace(spaceEntity);
    spaceMembership.setSpaceId(space.getId());

    spaceMembership.setRole(type);
    switch (type) {
    case "invited":
      spaceMembership.setStatus("invited");
      break;
    case "pending":
      spaceMembership.setStatus("pending");
      break;
    case "ignored":
      spaceMembership.setStatus("ignored");
      break;
    default:
      spaceMembership.setStatus("approved");
    }
    return spaceMembership;
  }

  public static ActivityEntity buildEntityFromActivity(ExoSocialActivity activity,
                                                       Identity authentiatedUser,
                                                       String restPath,
                                                       String expand) {
    return buildEntityFromActivity(activity, authentiatedUser, restPath, expand, null);
  }

  /**
   * @param unreadItems unread markers of the authenticated user already read by
   *          {@link #loadUnreadItems(List, Identity, String)}, or null to read
   *          them for this activity alone
   */
  public static ActivityEntity buildEntityFromActivity(ExoSocialActivity activity,
                                                       Identity authentiatedUser,
                                                       String restPath,
                                                       String expand,
                                                       Map<MetadataObject, List<MetadataItem>> unreadItems) {
    if (activity.isComment() || activity.getParentId() != null) {
      CommentEntity commentEntity = buildEntityFromComment(activity, authentiatedUser, restPath, expand, false);
      DataEntity as = getActivityStream(getActivityManager().getParentActivity(activity), restPath, authentiatedUser);
      commentEntity.setActivityStream(as);
      return commentEntity;
    }
    Locale userLocale = getLocale();
    MentionUtils.substituteRoleWithLocale(activity, userLocale);
    List<String> expandFields;
    if (StringUtils.isBlank(expand)) {
      expandFields = Collections.emptyList();
    } else {
      expandFields = Arrays.asList(expand.split(","));
    }

    if (activity.getTitleId() != null) {
      I18NActivityProcessor i18NActivityProcessor = ExoContainerContext.getService(I18NActivityProcessor.class);
      activity = i18NActivityProcessor.process(activity, userLocale);
    }

    Identity poster = getIdentityManager().getIdentity(activity.getPosterId());
    ActivityEntity activityEntity = new ActivityEntity(activity);
    activityEntity.setHref(RestUtils.getRestUrl(ACTIVITIES_TYPE, activity.getId(), restPath));
    LinkEntity identityLink;
    if (expandFields.contains(RestProperties.IDENTITY)) {
      identityLink = new LinkEntity(buildEntityIdentity(poster, restPath, expand));
    } else {
      identityLink = new LinkEntity(RestUtils.getRestUrl(IDENTITIES_TYPE, activity.getPosterId(), restPath));
    }
    activityEntity.setIdentity(identityLink);
    transformHtmlContent(activityEntity);
    activityEntity.setOwner(getActivityOwner(poster, restPath, activity.getSpaceId()));
    activityEntity.setMentions(getActivityMentions(activity, restPath));
    activityEntity.setAttachments(new ArrayList<>());
    boolean canEdit = getActivityManager().isActivityEditable(activity, getCurrentUserIdentity());
    activityEntity.setCanEdit(canEdit);
    boolean canDelete = getActivityManager().isActivityDeletable(activity, getCurrentUserIdentity());
    activityEntity.setCanDelete(canDelete);
    boolean canManage = getActivityManager().isActivityManageable(activity, getCurrentUserIdentity());
    activityEntity.setCanManage(canManage);
    boolean canPin = getActivityManager().canPinActivity(activity, authentiatedUser);
    activityEntity.setCanPin(canPin);
    activityEntity.setCanReport(canReportActivity(activity, authentiatedUser));
    activityEntity.setHasReported(hasReportedActivity(activity, authentiatedUser));
    activityEntity.setCategoryIds(activity.getCategoryIds());

    LinkEntity commentLink;
    if (expandFields.contains(COMMENTS_TYPE)) {
      List<DataEntity> commentsEntity = buildEntityFromComment(activity,
                                                               authentiatedUser,
                                                               restPath,
                                                               "",
                                                               false,
                                                               RestUtils.DEFAULT_OFFSET,
                                                               RestUtils.DEFAULT_LIMIT);
      RealtimeListAccess<ExoSocialActivity> listAccess = getActivityManager().getCommentsWithListAccess(activity, true);

      commentLink = new LinkEntity(commentsEntity);
      activityEntity.setCommentsCount(listAccess.getSize());
    } else if (expandFields.contains(COMMENTS_PREVIEW_TYPE)) {
      List<DataEntity> commentsEntity = buildCommentsPreview(activity, authentiatedUser, restPath, expand);
      RealtimeListAccess<ExoSocialActivity> listAccess = getActivityManager().getCommentsWithListAccess(activity, true);

      commentLink = new LinkEntity(commentsEntity);
      activityEntity.setCommentsCount(listAccess.getSize());
    } else {
      commentLink = new LinkEntity(getCommentsActivityRestUrl(activity.getId(), restPath));
      activityEntity.setCommentsCount(activity.getCommentedIds() == null ? 0 : activity.getCommentedIds().length);
    }
    activityEntity.setComments(commentLink);

    if (expandFields.contains(LIKES_TYPE)) {
      List<DataEntity> likesEntity = buildEntityFromLike(activity,
                                                         restPath,
                                                         "",
                                                         RestUtils.DEFAULT_OFFSET,
                                                         DEFAULT_LIKERS_LIMIT);
      activityEntity.setLikes(new LinkEntity(likesEntity));
    } else {
      activityEntity.setLikes(new LinkEntity(getLikesActivityRestUrl(activity.getId(), restPath)));
    }

    activityEntity.setLikesCount(activity.getLikeIdentityIds() == null ? 0 : activity.getLikeIdentityIds().length);
    activityEntity.setHasLiked(ArrayUtils.contains(activity.getLikeIdentityIds(), authentiatedUser.getId()));
    activityEntity.setHasCommented(ArrayUtils.contains(activity.getCommentedIds(), authentiatedUser.getId()));

    activityEntity.setCreateDate(RestUtils.formatISO8601(new Date(activity.getPostedTime())));
    activityEntity.setUpdateDate(RestUtils.formatISO8601(activity.getUpdated()));
    activityEntity.setPinned(activity.isPinned());
    activityEntity.setPinDate(activity.getPinDate());
    activityEntity.setPinAuthorId(activity.getPinAuthorId());

    DataEntity as = getActivityStream(activity, restPath, authentiatedUser);
    activityEntity.setActivityStream(as);

    //
    updateCachedLastModifiedValue(activity.getUpdated());
    if (expandFields.contains(RestProperties.SHARED) && activity.getTemplateParams() != null
        && activity.getTemplateParams().containsKey(ActivityManager.SHARED_ACTIVITY_ID_PARAM)) {
      String originalActivityId = activity.getTemplateParams().get(ActivityManager.SHARED_ACTIVITY_ID_PARAM);
      if (StringUtils.isNotBlank(originalActivityId)) {
        ExoSocialActivity originalActivity = getActivityManager().getActivity(originalActivityId);
        if (originalActivity != null) {
          ActivityEntity originalActivityEntity = buildEntityFromActivity(originalActivity,
                                                                          authentiatedUser,
                                                                          restPath,
                                                                          expand.replace(RestProperties.SHARED, ""),
                                                                          unreadItems);
          activityEntity.setOriginalActivity(originalActivityEntity.getDataEntity());
        }
      }
    }
    if (activity.getLinkedProcessedEntities() != null) {
      activityEntity.getDataEntity().putAll(activity.getLinkedProcessedEntities());
    }
    Map<String, List<MetadataItemEntity>> activityMetadatasToPublish = retrieveMetadataItems(activity,
                                                                                             authentiatedUser,
                                                                                             unreadItems);
    if (MapUtils.isNotEmpty(activityMetadatasToPublish)) {
      activityEntity.setMetadatas(activityMetadatasToPublish);
    }
    if (expandFields.contains(TOTAL_COMMENTS_COUNT)) {
      activityEntity.setTotalCommentsCount(getActivityManager().getNumberOfAllComments(activity.getId()));
    }
    if (expandFields.contains(VIEWERS_COUNT)) {
      activityEntity.setViewersCount(getActivityViewersCount(activity));
    }
    return activityEntity;
  }

  public static ActivitySearchResultEntity buildEntityFromActivitySearchResult(ActivitySearchResult activitySearchResult) {
    ActivitySearchResultEntity entity = new ActivitySearchResultEntity(activitySearchResult);
    if (CollectionUtils.isNotEmpty(entity.getExcerpts())) {
      entity.setExcerpts(entity.getExcerpts()
                               .stream()
                               .map(text -> HtmlUtils.transform(text,
                                                                new HtmlTransformerContext(getCurrentUserIdentity(),
                                                                                           getLocale(),
                                                                                           true)))
                               .toList());
    }
    return entity;
  }

  /**
   * Reads in one query the unread markers of a user on the posts of a list of
   * activities, and of the activities they share when expanded. The cached
   * activities do not hold those markers.
   *
   * @return markers by metadata object, with an entry, possibly empty, for each
   *         object that can hold one
   */
  public static Map<MetadataObject, List<MetadataItem>> loadUnreadItems(List<ExoSocialActivity> activities,
                                                                        Identity user,
                                                                        String expand) {
    List<ExoSocialActivity> renderedActivities = new ArrayList<>(activities);
    if (StringUtils.isNotBlank(expand) && Arrays.asList(expand.split(",")).contains(RestProperties.SHARED)) {
      for (ExoSocialActivity activity : activities) {
        String originalActivityId = activity.getTemplateParams() == null ? null :
                                                                         activity.getTemplateParams()
                                                                                 .get(ActivityManager.SHARED_ACTIVITY_ID_PARAM);
        if (StringUtils.isNotBlank(originalActivityId)) {
          ExoSocialActivity originalActivity = getActivityManager().getActivity(originalActivityId);
          if (originalActivity != null) {
            renderedActivities.add(originalActivity);
          }
        }
      }
    }
    Map<MetadataObject, List<MetadataItem>> unreadItems = new HashMap<>();
    renderedActivities.stream()
                      .filter(EntityBuilder::canHoldUnreadItems)
                      .forEach(activity -> unreadItems.put(activity.getMetadataObject(), new ArrayList<>()));
    if (unreadItems.isEmpty()) {
      return unreadItems;
    }
    long userId = Long.parseLong(user.getId());
    MetadataKey unreadKey = new MetadataKey(SpaceWebNotificationService.UNREAD_METADATA_TYPE_NAME,
                                            String.valueOf(userId),
                                            userId);
    getMetadataService().getMetadataItemsByMetadataAndObjects(unreadKey, new ArrayList<>(unreadItems.keySet()))
                        .forEach(item -> {
                          List<MetadataItem> objectItems = unreadItems.get(item.getObject());
                          if (objectItems != null) {
                            objectItems.add(item);
                          }
                        });
    return unreadItems;
  }

  /**
   * A marker is only set on the post of a space, never on a comment
   */
  private static boolean canHoldUnreadItems(ExoSocialActivity activity) {
    return !activity.isComment()
           && activity.getParentId() == null
           && activity.getMetadataObject().getSpaceId() > 0;
  }

  public static Map<String, List<MetadataItemEntity>> retrieveMetadataItems(ExoSocialActivity activity,
                                                                            Identity authentiatedUser) {
    return retrieveMetadataItems(activity, authentiatedUser, null);
  }

  public static Map<String, List<MetadataItemEntity>> retrieveMetadataItems(ExoSocialActivity activity,
                                                                            Identity authentiatedUser,
                                                                            Map<MetadataObject, List<MetadataItem>> unreadItems) {
    Map<String, List<MetadataItem>> activityMetadatas = activity.getMetadatas();
    if (canHoldUnreadItems(activity)) {
      MetadataObject metadataObject = activity.getMetadataObject();
      List<MetadataItem> readerUnreadItems = unreadItems == null ? null : unreadItems.get(metadataObject);
      if (readerUnreadItems == null) {
        readerUnreadItems = loadUnreadItems(Collections.singletonList(activity), authentiatedUser, null).get(metadataObject);
      }
      if (CollectionUtils.isNotEmpty(readerUnreadItems)) {
        // A copy: the activity's map is the cached one, shared by every reader
        activityMetadatas = activityMetadatas == null ? new HashMap<>() : new HashMap<>(activityMetadatas);
        activityMetadatas.put(SpaceWebNotificationService.UNREAD_METADATA_TYPE_NAME, readerUnreadItems);
      }
    }
    if (MapUtils.isEmpty(activityMetadatas)) {
      return null;// NOSONAR
    }
    long authentiatedUserId = Long.parseLong(authentiatedUser.getId());
    Identity owner = getStreamOwnerIdentity(activity);
    long streamOwnerId = owner == null ? 0 : Long.parseLong(owner.getId());
    Map<String, List<MetadataItemEntity>> activityMetadatasToPublish = new HashMap<>();
    Set<Entry<String, List<MetadataItem>>> metadataEntries = activityMetadatas.entrySet();
    for (Entry<String, List<MetadataItem>> metadataEntry : metadataEntries) {
      String metadataType = metadataEntry.getKey();
      if (ActivityReportService.METADATA_TYPE_NAME.equals(metadataType)) {
        // Reports are never published as metadata items, whoever the caller
        // is, the reporter included: callers only get the derived
        // canReport/hasReported flags
        continue;
      }
      List<MetadataItem> metadataItems = metadataEntry.getValue();
      if (MapUtils.isNotEmpty(activityMetadatas)) {
        List<MetadataItemEntity> activityMetadataEntities =
                                                          metadataItems.stream()
                                                                       .filter(metadataItem -> metadataItem.getMetadata()
                                                                                                           .getAudienceId()
                                                                           == 0
                                                                                               || metadataItem.getMetadata()
                                                                                                              .getAudienceId()
                                                                                                   == streamOwnerId
                                                                                               || metadataItem.getMetadata()
                                                                                                              .getAudienceId()
                                                                                                   == authentiatedUserId)
                                                                       .map(metadataItem -> new MetadataItemEntity(metadataItem.getId(),
                                                                                                                   metadataItem.getMetadata()
                                                                                                                               .getName(),
                                                                                                                   metadataItem.getObjectType(),
                                                                                                                   metadataItem.getObjectId(),
                                                                                                                   metadataItem.getParentObjectId(),
                                                                                                                   metadataItem.getCreatorId(),
                                                                                                                   metadataItem.getMetadata()
                                                                                                                               .getAudienceId(),
                                                                                                                   metadataItem.getProperties()))
                                                                       .toList();
        if (ReactionService.METADATA_TYPE_NAME.equals(metadataType)) {
          activityMetadataEntities = capReactionItems(activityMetadataEntities, authentiatedUserId);
          activityMetadataEntities.forEach(reactionItem -> reactionItem.setName(ReactionStorage.decodeReactionId(reactionItem.getName())));
        }
        if (CollectionUtils.isNotEmpty(activityMetadataEntities)) {
          activityMetadatasToPublish.put(metadataType, activityMetadataEntities);
        }
      }
    }
    return activityMetadatasToPublish;
  }

  /**
   * Bounds the published reactions items to
   * {@link EntityBuilder#REACTIONS_PUBLISHED_LIMIT} per entity — payload must
   * not grow with the reactors count on the stream endpoints. The
   * authenticated user's own item is always kept (the UI derives the user's
   * current reaction from it).
   */
  static List<MetadataItemEntity> capReactionItems(List<MetadataItemEntity> reactionItems, long authentiatedUserId) {
    if (reactionItems.size() <= REACTIONS_PUBLISHED_LIMIT) {
      return reactionItems;
    }
    List<MetadataItemEntity> cappedItems = new ArrayList<>();
    reactionItems.stream()
                 .filter(item -> item.getCreatorId() == authentiatedUserId)
                 .findFirst()
                 .ifPresent(cappedItems::add);
    reactionItems.stream()
                 .filter(item -> item.getCreatorId() != authentiatedUserId)
                 .limit(REACTIONS_PUBLISHED_LIMIT - (long) cappedItems.size())
                 .forEach(cappedItems::add);
    return cappedItems;
  }

  public static void buildActivityFromEntity(ActivityEntity model, ExoSocialActivity activity) {
    if (model.getTitle() != null && !model.getTitle().equals(activity.getTitle())) {
      activity.setTitle(model.getTitle());
    }
    if (model.getBody() != null && !model.getBody().equals(activity.getBody())) {
      activity.setBody(model.getBody());
    }
    if (StringUtils.isNotBlank(model.getType())) {
      activity.setType(model.getType());
    }
    Map<String, Object> templateParams = model.getTemplateParams();

    buildActivityParamsFromEntity(activity, templateParams);
  }

  public static void buildActivityParamsFromEntity(ExoSocialActivity activity, Map<String, ?> templateParams) {
    Map<String, String> currentTemplateParams =
                                              activity.getTemplateParams() == null ? new HashMap<>() :
                                                                                   new HashMap<>(activity.getTemplateParams());
    if (templateParams != null) {
      templateParams.forEach((name, value) -> currentTemplateParams.put(name, (String) value));
    }
    Iterator<Entry<String, String>> entries = currentTemplateParams.entrySet().iterator();
    while (entries.hasNext()) {
      Map.Entry<String, String> entry = entries.next();
      if (entry != null) {
        if (StringUtils.isBlank(entry.getValue())) {
          entry.setValue("");
        } else if (StringUtils.equals(entry.getValue(), "-")) {
          entry.setValue(null);
        }
      }
    }
    activity.setTemplateParams(currentTemplateParams);
  }

  public static boolean expandSubComments(String expand) {
    if (StringUtils.isNotEmpty(expand)) {
      List<String> expandFields = Arrays.asList(expand.split(","));
      return expandFields.contains(RestProperties.SUB_COMMENTS);
    } else {
      return false;
    }
  }

  public static CommentEntity buildEntityFromComment(ExoSocialActivity comment,
                                                     Identity authentiatedUser,
                                                     String restPath,
                                                     String expand,
                                                     boolean isBuildList) {
    Identity poster = getIdentityManager().getIdentity(comment.getPosterId());
    Locale userLocale = getLocale();
    if (comment.getTitleId() != null) {
      I18NActivityProcessor i18NActivityProcessor = ExoContainerContext.getService(I18NActivityProcessor.class);
      comment = i18NActivityProcessor.process(comment, userLocale);
    }
    MentionUtils.substituteRoleWithLocale(comment, userLocale);

    CommentEntity commentEntity = new CommentEntity(comment);
    commentEntity.setHref(RestUtils.getRestUrl(ACTIVITIES_TYPE, comment.getId(), restPath));

    List<String> expandFields = new ArrayList<>();
    if (StringUtils.isNotEmpty(expand)) {
      expandFields = Arrays.asList(expand.split(","));
    }

    LinkEntity identityLink;
    if (expandFields.contains(RestProperties.IDENTITY)) {
      identityLink = new LinkEntity(buildEntityIdentity(poster, restPath, null));
    } else {
      identityLink = new LinkEntity(RestUtils.getRestUrl(IDENTITIES_TYPE, comment.getPosterId(), restPath));
    }
    commentEntity.setIdentity(identityLink);
    if (poster != null) {
      commentEntity.setPoster(poster.getRemoteId());
      commentEntity.setOwner(getActivityOwner(poster, restPath, getActivityManager().getParentActivity(comment).getSpaceId()));
    }
    if (comment.getBody() == null) {
      commentEntity.setBody(comment.getTitle());
    }
    commentEntity.setParentCommentId(comment.getParentCommentId());
    transformHtmlContent(commentEntity);
    commentEntity.setMentions(getActivityMentions(comment, restPath));
    if (expandFields.contains(RestProperties.LIKES)) {
      commentEntity.setLikes(new LinkEntity(buildEntityFromLike(comment,
                                                                restPath,
                                                                null,
                                                                RestUtils.DEFAULT_OFFSET,
                                                                RestUtils.HARD_LIMIT)));
    } else {
      commentEntity.setLikes(new LinkEntity(RestUtils.getBaseRestUrl() + "/" + VersionResources.VERSION_ONE +
          "/social/activities/" + comment.getId() + "/likes"));
    }
    commentEntity.setCreateDate(RestUtils.formatISO8601(new Date(comment.getPostedTime())));
    commentEntity.setUpdateDate(RestUtils.formatISO8601(comment.getUpdated()));
    commentEntity.setActivity(RestUtils.getRestUrl(ACTIVITIES_TYPE, comment.getParentId(), restPath));
    commentEntity.setActivityId(comment.getParentId());
    boolean canEdit = getActivityManager().isActivityEditable(comment, getCurrentUserIdentity());
    commentEntity.setCanEdit(canEdit);
    boolean canDelete = getActivityManager().isActivityDeletable(comment, getCurrentUserIdentity());
    commentEntity.setCanDelete(canDelete);
    commentEntity.setLikesCount(comment.getLikeIdentityIds() == null ? 0 : comment.getLikeIdentityIds().length);
    commentEntity.setCommentsCount(comment.getCommentedIds() == null ? 0 : comment.getCommentedIds().length);
    commentEntity.setHasCommented(ArrayUtils.contains(comment.getCommentedIds(), authentiatedUser.getId()));
    commentEntity.setHasLiked(ArrayUtils.contains(comment.getLikeIdentityIds(), authentiatedUser.getId()));
    commentEntity.setCanReport(canReportActivity(comment, authentiatedUser));
    commentEntity.setHasReported(hasReportedActivity(comment, authentiatedUser));
    Map<String, List<MetadataItemEntity>> activityMetadatasToPublish = retrieveMetadataItems(comment, authentiatedUser);
    if (MapUtils.isNotEmpty(activityMetadatasToPublish)) {
      commentEntity.setMetadatas(activityMetadatasToPublish);
    }
    //
    if (!isBuildList) {
      updateCachedLastModifiedValue(comment.getUpdated());
    }
    //
    return commentEntity;
  }

  public static List<DataEntity> buildEntityFromComment(ExoSocialActivity activity,
                                                        Identity authentiatedUser,
                                                        String restPath,
                                                        String expand,
                                                        boolean sortDescending,
                                                        int offset,
                                                        int limit) {
    List<DataEntity> commentsEntity = new ArrayList<>();
    boolean expandSubComments = expandSubComments(expand);
    RealtimeListAccess<ExoSocialActivity> listAccess = getActivityManager().getCommentsWithListAccess(activity,
                                                                                                      expandSubComments,
                                                                                                      sortDescending);
    List<ExoSocialActivity> comments = listAccess.loadAsList(offset, limit);
    if (expandSubComments) {
      for (ExoSocialActivity comment : comments) {
        if (StringUtils.isBlank(comment.getParentCommentId())) {
          Set<String> commenters = comments.stream()
                                           .filter(tmpComment -> StringUtils.equals(tmpComment.getParentCommentId(),
                                                                                    comment.getId()))
                                           .map(ExoSocialActivity::getPosterId)
                                           .collect(Collectors.toSet());
          comment.setCommentedIds(commenters.toArray(new String[commenters.size()]));
        }
      }
    }
    for (ExoSocialActivity comment : comments) {
      CommentEntity commentInfo = buildEntityFromComment(comment, authentiatedUser, restPath, expand, true);
      commentsEntity.add(commentInfo.getDataEntity());
    }
    return commentsEntity;
  }

  /**
   * Builds the last comments of an activity, newest first, each followed by its
   * newest replies when sub comments are expanded. Each comment then has the
   * number of all its replies, as not all of them are built.
   */
  private static List<DataEntity> buildCommentsPreview(ExoSocialActivity activity,
                                                       Identity authentiatedUser,
                                                       String restPath,
                                                       String expand) {
    if (!expandSubComments(expand)) {
      return buildEntityFromComment(activity, authentiatedUser, restPath, expand, true, 0, COMMENTS_PREVIEW_LIMIT);
    }
    ActivityManager activityManager = getActivityManager();
    List<ExoSocialActivity> comments = activityManager.getCommentsWithListAccess(activity, false, true)
                                                      .loadAsList(0, COMMENTS_PREVIEW_LIMIT);
    Map<String, SubCommentsPreview> previews =
                                             activityManager.getSubCommentsPreviews(comments.stream()
                                                                                            .map(ExoSocialActivity::getId)
                                                                                            .toList(),
                                                                                    COMMENTS_PREVIEW_REPLIES_LIMIT);
    List<DataEntity> commentsEntity = new ArrayList<>();
    for (ExoSocialActivity comment : comments) {
      SubCommentsPreview preview = previews.getOrDefault(comment.getId(),
                                                         new SubCommentsPreview(Collections.emptyList(),
                                                                                0,
                                                                                Collections.emptySet()));
      comment.setCommentedIds(preview.posterIds().toArray(new String[0]));
      CommentEntity commentEntity = buildEntityFromComment(comment, authentiatedUser, restPath, expand, true);
      commentEntity.setSubCommentsSize(preview.size());
      commentsEntity.add(commentEntity.getDataEntity());
      preview.lastSubComments()
             .forEach(reply -> commentsEntity.add(buildEntityFromComment(reply, authentiatedUser, restPath, expand, true)
                                                                                                                         .getDataEntity()));
    }
    return commentsEntity;
  }

  public static List<DataEntity> buildEntityFromLike(ExoSocialActivity activity,
                                                     String restPath,
                                                     String expand,
                                                     int offset,
                                                     int limit) {
    List<DataEntity> likesEntity = new ArrayList<>();
    List<String> likerIds = Arrays.asList(activity.getLikeIdentityIds());

    int startIndex = offset;
    if (offset >= likerIds.size()) {
      startIndex = likerIds.isEmpty() ? 0 : likerIds.size() - 1;
    }
    int toIndex = startIndex + limit;
    if (toIndex > likerIds.size()) {
      toIndex = likerIds.size();
    }

    if (toIndex > startIndex) {
      likerIds = likerIds.subList(startIndex, toIndex);
    }
    IdentityManager identityManager = getIdentityManager();
    for (String likerId : likerIds) {
      ProfileEntity likerInfo = buildEntityProfile(identityManager.getIdentity(likerId).getRemoteId(), restPath, expand);
      likesEntity.add(likerInfo.getDataEntity());
    }
    return likesEntity;
  }

  /**
   * Get a RelationshipEntity from a relationship in order to build a json
   * object for the rest service
   *
   * @param relationship the provided relationship
   * @param restPath base REST path
   * @param expand which fields to expand from relationship and identities
   * @param isSymetric whether the relationship is semetric or not
   * @return a RelationshipEntity
   */
  public static RelationshipEntity buildEntityRelationship(Relationship relationship,
                                                           String restPath,
                                                           String expand,
                                                           boolean isSymetric) {
    if (relationship == null) {
      return new RelationshipEntity();
    }
    RelationshipEntity relationshipEntity = new RelationshipEntity(relationship.getId());
    relationshipEntity.setHref(RestUtils.getRestUrl(USERS_RELATIONSHIP_TYPE, relationship.getId(), restPath));

    List<String> expandFields = new ArrayList<>();
    if (StringUtils.isNotEmpty(expand)) {
      expandFields = Arrays.asList(expand.split(","));
    }

    LinkEntity sender;
    if (expandFields.contains(RestProperties.SENDER)) {
      sender = new LinkEntity(buildEntityProfile(relationship.getSender().getProfile(), restPath, expand));
    } else {
      sender = new LinkEntity(RestUtils.getRestUrl(USERS_TYPE, relationship.getSender().getRemoteId(), restPath));
    }
    relationshipEntity.setDataSender(sender);

    LinkEntity receiver;
    if (expandFields.contains(RestProperties.RECEIVER)) {
      receiver = new LinkEntity(buildEntityProfile(relationship.getReceiver().getProfile(), restPath, expand));
    } else {
      receiver = new LinkEntity(RestUtils.getRestUrl(USERS_TYPE, relationship.getReceiver().getRemoteId(), restPath));
    }
    relationshipEntity.setDataReceiver(receiver);

    relationshipEntity.setStatus(relationship.getStatus().name());
    if (isSymetric) {
      relationshipEntity.setSymetric(relationship.isSymetric());
    }
    updateCachedEtagValue(getEtagValue(relationship.getId()));
    return relationshipEntity;
  }

  public static List<DataEntity> buildRelationshipEntities(List<Relationship> relationships, UriInfo uriInfo) {
    List<DataEntity> infos = new ArrayList<>();
    for (Relationship relationship : relationships) {
      //
      infos.add(buildEntityRelationship(relationship,
                                        uriInfo.getPath(),
                                        RestUtils.getQueryParam(uriInfo, "expand"),
                                        true)
                                             .getDataEntity());
    }
    return infos;
  }

  /**
   * update the SpaceMemberShip between the user and the space as ignored and
   * then update also the MemberShipType used in
   * SpaceMembershipRestResourcesV1.java
   *
   * @param space suggested space to ignore
   * @param userId user ignoring suggested space
   * @param type role to use for space membership
   * @param restPath base REST path
   * @param expand which fields to expand from relationship and identities
   * @return built {@link SpaceMembershipEntity}
   */
  public static SpaceMembershipEntity createSpaceMembershipForIgnoredStatus(Space space,
                                                                            String userId,
                                                                            String type,
                                                                            String restPath,
                                                                            String expand) {
    String id = space.getPrettyName() + ":" + userId + ":" + type;
    SpaceMembershipEntity spaceMembership = new SpaceMembershipEntity(id);
    spaceMembership.setHref(RestUtils.getRestUrl(SPACES_MEMBERSHIP_TYPE, id, restPath));

    List<String> expandFields;
    if (StringUtils.isBlank(expand)) {
      expandFields = Collections.emptyList();
    } else {
      expandFields = Arrays.asList(expand.split(","));
    }

    LinkEntity userEntity;
    if (expandFields.contains(USERS_TYPE)) {
      userEntity = new LinkEntity(buildEntityProfile(userId, restPath, expand));
    } else {
      userEntity = new LinkEntity(RestUtils.getRestUrl(USERS_TYPE, userId, restPath));
    }
    spaceMembership.setDataUser(userEntity);

    LinkEntity spaceEntity;
    if (expandFields.contains(SPACES_TYPE)) {
      spaceEntity = new LinkEntity(buildEntityProfile(userId, restPath, expand));
    } else {
      spaceEntity = new LinkEntity(RestUtils.getRestUrl(SPACES_TYPE, space.getId(), restPath));
    }
    spaceMembership.setDataSpace(spaceEntity);
    spaceMembership.setRole(type);
    spaceMembership.setStatus("ignored");
    return spaceMembership;
  }

  private static DataEntity getActivityOwner(Identity owner, String restPath, String spaceId) {
    BaseEntity mentionEntity = new BaseEntity(owner.getId());
    mentionEntity.setHref(RestUtils.getRestUrl(getIdentityType(owner), getIdentityId(owner), restPath));
    if (spaceId != null && !spaceId.isEmpty()) {
      SpaceService spaceService = getSpaceService();
      Space space = spaceService.getSpaceById(spaceId);
      boolean isMember = spaceService.isMember(space, owner.getRemoteId());
      mentionEntity.setProperty("isMember", isMember);
    }
    return mentionEntity.getDataEntity();
  }

  private static String getIdentityType(Identity owner) {
    return OrganizationIdentityProvider.NAME.equals(owner.getProviderId()) ? USERS_TYPE : SPACES_TYPE;
  }

  private static String getIdentityId(Identity identity) {
    if (OrganizationIdentityProvider.NAME.equals(identity.getProviderId())) {
      return identity.getRemoteId();
    } else {
      String spacePrettyName = identity.getRemoteId();
      SpaceService spaceService = getSpaceService();
      Space space = spaceService.getSpaceByPrettyName(spacePrettyName);
      return space.getId();
    }
  }

  private static List<DataEntity> getActivityMentions(ExoSocialActivity activity, String restPath) {
    List<DataEntity> mentions = new ArrayList<>();
    IdentityManager identityManager = getIdentityManager();
    for (String mentionner : activity.getMentionedIds()) {
      String mentionnerId = mentionner.split("@")[0];
      mentions.add(getActivityOwner(identityManager.getIdentity(mentionnerId), restPath, null));
    }
    return mentions;
  }

  /**
   * Get the activityStream's information related to the activity.
   *
   * @param activity {@link ExoSocialActivity} to retrieve its Stream
   *          information
   * @param restPath base REST path
   * @param authentiatedUser the viewer
   * @return activityStream object, null if the viewer has no permission to view
   *         activity
   */
  private static DataEntity getActivityStream(ExoSocialActivity activity, String restPath, Identity authentiatedUser) {
    if (activity.isComment() || activity.getParentId() != null) {
      activity = getActivityManager().getParentActivity(activity);
    }

    DataEntity as = new DataEntity();
    Identity owner = getStreamOwnerIdentity(activity);
    if (owner != null) {
      if (owner.isUser()) { // case of user activity
        as.put(RestProperties.TYPE, USER_ACTIVITY_TYPE);
      } else if (owner.isSpace()) { // case of space activity
        as.put(RestProperties.TYPE, SPACE_ACTIVITY_TYPE);

        Space space = getSpaceService().getSpaceByPrettyName(owner.getRemoteId());
        as.put(RestProperties.SPACE,
               buildEntityFromSpace(space,
                                    authentiatedUser.getRemoteId(),
                                    restPath,
                                    RestProperties.FAVORITE + "," + RestProperties.MUTED));
      }
      as.put(RestProperties.ID, owner.getRemoteId());
    }
    return as;
  }

  private static boolean canReportActivity(ExoSocialActivity activity, Identity authentiatedUser) {
    if (StringUtils.equals(activity.getPosterId(), authentiatedUser.getId())) {
      return false;
    }
    // read-path eligibility only: the create guard stays the authority
    Identity streamOwner = getStreamOwnerIdentity(activity);
    return streamOwner != null && streamOwner.isSpace();
  }

  private static boolean hasReportedActivity(ExoSocialActivity activity, Identity authentiatedUser) {
    Map<String, List<MetadataItem>> activityMetadatas = activity.getMetadatas();
    if (MapUtils.isEmpty(activityMetadatas)
        || CollectionUtils.isEmpty(activityMetadatas.get(ActivityReportService.METADATA_TYPE_NAME))) {
      return false;
    }
    long authentiatedUserId = Long.parseLong(authentiatedUser.getId());
    return activityMetadatas.get(ActivityReportService.METADATA_TYPE_NAME)
                            .stream()
                            .anyMatch(item -> item.getCreatorId() == authentiatedUserId
                                              && (item.getProperties() == null
                                                  || !ActivityReportService.STATUS_STALE.equals(item.getProperties()
                                                                                                    .get(ActivityReportService.STATUS_PROPERTY))));
  }

  private static Identity getStreamOwnerIdentity(ExoSocialActivity activity) {
    if (activity.isComment() || activity.getParentId() != null) {
      activity = getActivityManager().getParentActivity(activity);
    }
    String streamOwner = activity.getStreamOwner();
    ActivityStream activityStream = activity.getActivityStream();
    ActivityStream.Type streamType = activityStream == null ? null : activityStream.getType();
    if (streamType == ActivityStream.Type.SPACE) {
      return getIdentityManager().getOrCreateSpaceIdentity(streamOwner);
    } else if (streamType == ActivityStream.Type.USER) {
      return getIdentityManager().getOrCreateUserIdentity(streamOwner);
    }
    // Unknown stream type: the name alone decides, a user first
    Identity owner = getIdentityManager().getOrCreateUserIdentity(streamOwner);
    if (owner == null) {
      owner = getIdentityManager().getOrCreateSpaceIdentity(streamOwner);
    }
    return owner;
  }

  private static void updateCachedEtagValue(int etagValue) {
    ApplicationContext ac = ApplicationContextImpl.getCurrent();
    Map<String, String> properties = ac.getProperties();
    ConcurrentHashMap<String, String> props = new ConcurrentHashMap<>(properties);

    if (props.containsKey(RestProperties.ETAG)) {
      props.remove(RestProperties.ETAG);
    }

    if (props.containsKey(RestProperties.UPDATE_DATE)) {
      props.remove(RestProperties.UPDATE_DATE);
    }

    ac.setProperty(RestProperties.ETAG, String.valueOf(etagValue));
    ApplicationContextImpl.setCurrent(ac);
  }

  private static void updateCachedLastModifiedValue(Date lastModifiedDate) {
    ApplicationContext ac = ApplicationContextImpl.getCurrent();
    Map<String, String> properties = ac.getProperties();
    ConcurrentHashMap<String, String> props = new ConcurrentHashMap<>(properties);

    if (props.containsKey(RestProperties.UPDATE_DATE)) {
      props.remove(RestProperties.UPDATE_DATE);
    }

    if (props.containsKey(RestProperties.ETAG)) {
      props.remove(RestProperties.ETAG);
    }

    ac.setProperty(RestProperties.UPDATE_DATE, String.valueOf(lastModifiedDate.getTime()));
    ApplicationContextImpl.setCurrent(ac);
  }

  private static int getEtagValue(String... properties) {
    final int prime = 31;
    int result = 0;

    for (String prop : properties) {
      if (prop != null) {
        result = prime * result + prop.hashCode();
      }
    }
    return result;
  }

  private static int getActivityViewersCount(ExoSocialActivity activity) {
    Map<String, List<MetadataItem>> activityMetadatas = activity.getMetadatas();
    if (MapUtils.isNotEmpty(activityMetadatas) && activityMetadatas.containsKey("viewers")) {
      List<MetadataItem> viewersMetadata = activityMetadatas.get("viewers");
      if (viewersMetadata != null && !viewersMetadata.isEmpty()) {
        MetadataItem viewers = viewersMetadata.get(0);
        Map<String, String> props = viewers.getProperties();
        String viewerIdsString = props.get("viewerIds");
        String[] ids = viewerIdsString.split(",");
        return ids.length;
      }
    }
    return 0;
  }

  /**
   * Get the rest url in order to load all comments of an activity
   *
   * @param activityId activity's id
   * @param restPath base REST path
   * @return path to access comments of the activity
   */
  public static String getCommentsActivityRestUrl(String activityId, String restPath) {
    return new StringBuffer(RestUtils.getRestUrl(ACTIVITIES_TYPE, activityId, restPath)).append("/")
                                                                                        .append("comments")
                                                                                        .toString();
  }

  /**
   * Get the rest url in order to load all likes of an activity
   *
   * @param activityId activity's id
   * @param restPath base REST path
   * @return path to access likes of the activity
   */
  public static String getLikesActivityRestUrl(String activityId, String restPath) {
    return new StringBuffer(RestUtils.getRestUrl(ACTIVITIES_TYPE, activityId, restPath)).append("/").append("likes").toString();
  }

  /**
   * Gets the response builder object constructed from the provided params.
   *
   * @param entity the identity
   * @param uriInfo the uri request info
   * @param mediaType the media type to be returned
   * @param status the status code
   * @return responseBuilder the response builder object
   */
  public static ResponseBuilder getResponseBuilder(Object entity, UriInfo uriInfo, MediaType mediaType, Response.Status status) {
    if (entity instanceof BaseEntity baseEntity) {
      entity = baseEntity.getDataEntity();
    }
    ResponseBuilder responseBuilder = Response.created(uriInfo.getAbsolutePath())
                                              .entity(entity)
                                              .type(mediaType.toString() + "; charset=utf-8")
                                              .status(status)
                                              .cacheControl(NO_CACHE_CC);
    if (hasPaging(entity)) {
      responseBuilder.header(LINK, buildLinkForHeader(entity, uriInfo.getAbsolutePath().toString()));
    }

    return responseBuilder;
  }

  /**
   * Gets the response object constructed from the provided params.
   *
   * @param entity the identity
   * @param uriInfo the uri request info
   * @param mediaType the media type to be returned
   * @param status the status code
   * @return response the response object
   */
  public static Response getResponse(Object entity, UriInfo uriInfo, MediaType mediaType, Response.Status status) {
    ResponseBuilder responseBuilder = getResponseBuilder(entity, uriInfo, mediaType, status);
    return responseBuilder.build();
  }

  private static boolean hasPaging(Object entity) {
    if (!(entity instanceof CollectionEntity)) {
      return false;
    }

    CollectionEntity rc = (CollectionEntity) entity;
    int size = rc.getSize();
    int offset = rc.getOffset();
    int limit = rc.getLimit(); // items per page

    return size > 0 && limit != 0 && offset <= size && size > limit;
  }

  /**
   * {@code
   * "https://localhost:8080/rest/users?offset=50&limit=25"
   *
   * Link: <https://localhost:8080/rest/users?offset=25&limit=25>; rel="previous",
   * <https://localhost:8080/rest/users?offset=75&limit=25>; rel="next"
   * }
   *
   * @param entity entity to compute its link
   * @param requestPath Request base path
   * @return Content of 'Link' header
   */
  public static Object buildLinkForHeader(Object entity, String requestPath) {
    CollectionEntity rc = (CollectionEntity) entity;
    int size = rc.getSize();
    int offset = rc.getOffset();
    int limit = rc.getLimit();

    StringBuilder linkHeader = new StringBuilder();

    if (hasNext(size, offset, limit)) {
      int nextOS = offset + limit;
      linkHeader.append(createLinkHeader(requestPath, nextOS, limit, NEXT_ACTION));
    }

    if (hasPrevious(offset, limit)) {
      int preOS = offset - limit;
      appendCommaIfNecessary(linkHeader);
      linkHeader.append(createLinkHeader(requestPath, preOS, limit, PREV_ACTION));
    }

    if (hasFirst(offset, limit)) {
      appendCommaIfNecessary(linkHeader);
      linkHeader.append(createLinkHeader(requestPath, 0, limit, FIRST_ACTION));
    }

    if (hasLast(size, offset, limit)) {
      int pages = (int) Math.ceil((double) size / limit);
      int lastOS = (pages - 1) * limit;
      appendCommaIfNecessary(linkHeader);
      linkHeader.append(createLinkHeader(requestPath, lastOS, limit, LAST_ACTION));
    }

    return linkHeader.toString();
  }

  private static boolean hasNext(int size, int offset, int limit) {
    return size > offset + limit;
  }

  private static boolean hasPrevious(int offset, int limit) {
    if (offset == 0) {
      return false;
    }

    return offset >= limit;
  }

  private static boolean hasFirst(int offset, int limit) {
    return hasPrevious(offset, limit);
  }

  private static boolean hasLast(int size, int offset, int limit) {
    if (offset + limit == size) {
      return false;
    }

    return hasNext(size, offset, limit);
  }

  private static void appendCommaIfNecessary(final StringBuilder linkHeader) {
    if (linkHeader.length() > 0) {
      linkHeader.append(", ");
    }
  }

  private static String createLinkHeader(String uri, int offset, int limit, String rel) {
    return "<" + uri + "?offset=" + offset + "&limit=" + limit + ">; rel=\"" + rel + "\"";
  }

  /**
   * Build rest binding entity from GroupSpaceBinding object
   *
   * @param binding the GroupSpaceBinding object
   * @return the GroupSpaceBindingEntity rest object
   */
  public static GroupSpaceBindingEntity buildEntityFromGroupSpaceBinding(GroupSpaceBinding binding) {
    GroupSpaceBindingEntity groupSpaceBindingEntity = new GroupSpaceBindingEntity();
    groupSpaceBindingEntity.setId(Long.toString(binding.getId()));
    groupSpaceBindingEntity.setSpaceId(binding.getSpaceId());
    groupSpaceBindingEntity.setGroup(binding.getGroup());
    return groupSpaceBindingEntity;
  }

  /**
   * Build rest group entity from group object
   *
   * @param group the group object
   * @return the groupNodeEntity rest object
   */
  public static GroupNodeEntity buildEntityFromGroup(Group group) {
    GroupNodeEntity groupNodeEntity = new GroupNodeEntity();
    groupNodeEntity.setId(group.getId());
    String groupName = group.getLabel() != null ? group.getLabel() : group.getGroupName();
    groupNodeEntity.setGroupName(groupName);
    String parentId = group.getParentId() == null ? "root" : group.getParentId();
    groupNodeEntity.setParentId(parentId);
    groupNodeEntity.setBound(false);
    groupNodeEntity.setChildGroupNodesEntities(new ArrayList<>());
    return groupNodeEntity;
  }

  /**
   * Build rest group entity from group name
   *
   * @param group the group name
   * @return the groupNodeEntity rest object
   */
  public static GroupNodeEntity buildEntityFromGroupId(String group) {
    GroupNodeEntity groupNodeEntity = new GroupNodeEntity();
    groupNodeEntity.setId(group);
    groupNodeEntity.setGroupName(group);
    groupNodeEntity.setParentId("");
    groupNodeEntity.setChildGroupNodesEntities(new ArrayList<>());
    return groupNodeEntity;
  }

  /**
   * Build rest bindingOperationReport entity from bindingOperationReport object
   *
   * @param bindingOperationReport the bindingOperationReport object
   * @return the bindingOperationReport rest object
   */
  public static GroupSpaceBindingOperationReportEntity buildEntityFromGroupSpaceBindingOperationReport(GroupSpaceBindingOperationReport bindingOperationReport) {
    GroupSpaceBindingOperationReportEntity operationReportEntity = new GroupSpaceBindingOperationReportEntity();
    operationReportEntity.setOperationType(bindingOperationReport.getAction());
    operationReportEntity.setBindingId(Long.toString(bindingOperationReport.getGroupSpaceBindingId()));
    operationReportEntity.setAddedUsersCount(Long.toString(bindingOperationReport.getAddedUsers()));
    operationReportEntity.setRemovedUsersCount(Long.toString(bindingOperationReport.getRemovedUsers()));
    Date startDate = bindingOperationReport.getStartDate();
    Date endDate = bindingOperationReport.getEndDate();
    operationReportEntity.setStartDate(startDate != null ? RestUtils.formatISO8601(startDate) : "null");
    operationReportEntity.setEndDate(endDate != null ? RestUtils.formatISO8601(endDate) : "null");
    return operationReportEntity;
  }

  /**
   * Build rest ProfilePropertySettingEntity from ProfilePropertySetting object
   *
   * @param profilePropertySetting the ProfilePropertySetting object
   * @return the ProfilePropertySettingEntity rest object
   */
  public static ProfilePropertySettingEntity buildEntityProfilePropertySetting(ProfilePropertySetting profilePropertySetting,
                                                                               ProfilePropertyService profilePropertyService,
                                                                               String objectType) {
    if (profilePropertySetting == null)
      return null;
    ProfileLabelService profileLabelService = CommonsUtils.getService(ProfileLabelService.class);
    ProfilePropertySettingEntity profilePropertySettingEntity = new ProfilePropertySettingEntity();
    profilePropertySettingEntity.setId(profilePropertySetting.getId());
    profilePropertySettingEntity.setActive(profilePropertySetting.isActive());
    profilePropertySettingEntity.setEditable(profilePropertySetting.isEditable());
    profilePropertySettingEntity.setDropdownList(profilePropertySetting.isDropdownList());
    profilePropertySettingEntity.setVisible(profilePropertySetting.isVisible());
    profilePropertySettingEntity.setPropertyName(profilePropertySetting.getPropertyName());
    profilePropertySettingEntity.setParentId(profilePropertySetting.getParentId());
    profilePropertySettingEntity.setGroupSynchronized(profilePropertySetting.isGroupSynchronized());
    profilePropertySettingEntity.setRequired(profilePropertySetting.isRequired());
    profilePropertySettingEntity.setOrder(profilePropertySetting.getOrder());
    profilePropertySettingEntity.setUpdated(profilePropertySetting.getUpdated());
    profilePropertySettingEntity.setMultiValued(profilePropertySetting.isMultiValued());
    profilePropertySettingEntity.setGroupSynchronizationEnabled(profilePropertyService.isGroupSynchronizedEnabledProperty(profilePropertySetting.getId()));
    profilePropertySettingEntity.setHiddenable(profilePropertyService.isPropertySettingHiddenable(profilePropertySetting.getId()));
    profilePropertySettingEntity.setIndexInAnalytics(profilePropertySetting.isIndexInAnalytics());
    profilePropertySettingEntity.setPropertyType(profilePropertySetting.getPropertyType());
    profilePropertySettingEntity.setLabels(profileLabelService.findLabelByObjectTypeAndObjectId(objectType,
                                                                                                String.valueOf(profilePropertySetting.getId())));
    profilePropertySettingEntity.setPropertyOptions(toProfilePropertyOptionEntities(profilePropertySetting.getPropertyOptions()));
    profilePropertySettingEntity.setDefault(profilePropertyService.isDefaultProperties(profilePropertySetting));
    profilePropertySettingEntity.setListedOnAccountForm(profilePropertySetting.isListedOnAccountForm());
    profilePropertySettingEntity.setListedOnRegistration(profilePropertySetting.isListedOnRegistration());
    return profilePropertySettingEntity;
  }

  public static List<ProfilePropertyOptionEntity> toProfilePropertyOptionEntities(List<ProfilePropertyOption> profilePropertyOptions) {
    if (profilePropertyOptions == null || profilePropertyOptions.isEmpty()) {
      return new ArrayList<>();
    }
    return toProfilePropertyOptionEntities(profilePropertyOptions, LocaleContextInfoUtils.getUserLocale(getCurrentUserName()));
  }

  /**
   * Builds the REST options of a profile attribute with their translated value
   * resolved in the given locale, for a caller whose language is not the
   * current user's, an anonymous one included
   *
   * @param  profilePropertyOptions the attribute's options
   * @param  locale                 the locale the translated values are
   *                                  resolved in
   * @return                        the REST options, empty when there are none
   */
  public static List<ProfilePropertyOptionEntity> toProfilePropertyOptionEntities(List<ProfilePropertyOption> profilePropertyOptions,
                                                                                  Locale locale) {
    if (profilePropertyOptions == null) {
      return new ArrayList<>();
    }
    return profilePropertyOptions.stream().map(option -> toProfilePropertyOptionEntity(option, locale)).toList();
  }

  /**
   * Build rest ProfilePropertySettingEntity list from ProfilePropertySetting
   * objects list
   *
   * @param profilePropertySettingList the ProfilePropertySetting objects list
   * @param userIdentityId user identity id
   * @return the ProfilePropertySettingEntity rest objects list
   */
  public static List<ProfilePropertySettingEntity> buildEntityProfilePropertySettingList(List<ProfilePropertySetting> profilePropertySettingList,
                                                                                         ProfilePropertyService profilePropertyService,
                                                                                         String objectType,
                                                                                         long userIdentityId) {
    if (profilePropertySettingList.isEmpty())
      return new ArrayList<>();

    List<Long> hiddenPropertyIds = profilePropertyService.getHiddenProfilePropertyIds(userIdentityId);
    List<ProfilePropertySettingEntity> profilePropertySettingsList = new ArrayList<>();
    for (ProfilePropertySetting propertySetting : profilePropertySettingList) {
      ProfilePropertySettingEntity profilePropertySettingEntity = buildEntityProfilePropertySetting(propertySetting,
                                                                                                    profilePropertyService,
                                                                                                    objectType);
      if (profilePropertySettingEntity != null) {
        profilePropertySettingEntity.setHidden(hiddenPropertyIds.contains(profilePropertySettingEntity.getId()));
        profilePropertySettingEntity.setUserCardFieldSettings(profilePropertyService.isUserCardFieldSettings(profilePropertySettingEntity.getPropertyName()));
        profilePropertySettingsList.add(profilePropertySettingEntity);
      }
    }
    for (int i = 0; i < profilePropertySettingsList.size(); i++) {
      ProfilePropertySettingEntity entity = profilePropertySettingsList.get(i);
      entity.setChildren(profilePropertySettingsList.stream()
                                                    .filter(element -> element.getParentId() != null
                                                                       && element.getParentId().equals(entity.getId()))
                                                    .toList());
      profilePropertySettingsList.set(i, entity);
    }
    return profilePropertySettingsList;
  }

  /**
   * Build ProfilePropertySetting from ProfilePropertySettingEntity object
   *
   * @param profilePropertySettingEntity the ProfilePropertySettingEntity object
   * @return the ProfilePropertySetting object
   */
  public static ProfilePropertySetting buildProfilePropertySettingFromEntity(ProfilePropertySettingEntity profilePropertySettingEntity,
                                                                             ProfilePropertyService profilePropertyService) {
    if (profilePropertySettingEntity == null)
      return null;

    ProfilePropertySetting profilePropertySetting = new ProfilePropertySetting();
    profilePropertySetting.setId(profilePropertySettingEntity.getId());
    profilePropertySetting.setActive(profilePropertySettingEntity.isActive());
    profilePropertySetting.setEditable(profilePropertySettingEntity.isEditable());
    profilePropertySetting.setDropdownList(profilePropertySettingEntity.isDropdownList());
    profilePropertySetting.setVisible(profilePropertySettingEntity.isVisible());
    profilePropertySetting.setPropertyName(profilePropertySettingEntity.getPropertyName());
    if (profilePropertySettingEntity.getParentId() == null || profilePropertySettingEntity.getParentId() == 0) {
      profilePropertySetting.setParentId(null);
    } else {
      profilePropertySetting.setParentId(profilePropertySettingEntity.getParentId());
    }
    profilePropertySetting.setGroupSynchronized(profilePropertySettingEntity.isGroupSynchronized());
    profilePropertySetting.setRequired(profilePropertySettingEntity.isRequired());
    profilePropertySetting.setOrder(profilePropertySettingEntity.getOrder());
    profilePropertySetting.setMultiValued(profilePropertySettingEntity.isMultiValued());
    profilePropertySetting.setHiddenbale(profilePropertySettingEntity.isHiddenable());
    profilePropertySetting.setIndexInAnalytics(profilePropertySettingEntity.isIndexInAnalytics());
    profilePropertySetting.setPropertyType(profilePropertySettingEntity.getPropertyType());
    profilePropertySetting.setPropertyOptions(toProfilePropertyOptions(profilePropertySettingEntity.getPropertyOptions()));
    profilePropertySetting.setUpdated(profilePropertySettingEntity.getUpdated());
    // A listing flag the client did not send keeps its stored value
    ProfilePropertySetting storedSetting = null;
    if (profilePropertySettingEntity.getId() != null
        && (profilePropertySettingEntity.getListedOnAccountForm() == null
            || profilePropertySettingEntity.getListedOnRegistration() == null)) {
      storedSetting = profilePropertyService.getProfileSettingById(profilePropertySettingEntity.getId());
    }
    profilePropertySetting.setListedOnAccountForm(profilePropertySettingEntity.getListedOnAccountForm() != null ?
                                                                                                             profilePropertySettingEntity.getListedOnAccountForm() :
                                                                                                             storedSetting != null
                                                                                                                 && storedSetting.isListedOnAccountForm());
    profilePropertySetting.setListedOnRegistration(profilePropertySettingEntity.getListedOnRegistration() != null ?
                                                                                                               profilePropertySettingEntity.getListedOnRegistration() :
                                                                                                               storedSetting != null
                                                                                                                   && storedSetting.isListedOnRegistration());
    return profilePropertySetting;
  }

  public static List<ProfilePropertyOption> toProfilePropertyOptions(List<ProfilePropertyOptionEntity> profilePropertyOptionEntities) {
    if (profilePropertyOptionEntities == null) {
      return new ArrayList<>();
    }
    return profilePropertyOptionEntities.stream()
                                        .map(option -> new ProfilePropertyOption(option.getId(),
                                                                                 option.getValue(),
                                                                                 option.getPropertySettingId(),
                                                                                 option.getTranslations()))
                                        .toList();
  }

  public static final <T> T fromJsonString(String value, Class<T> resultClass) {
    try {
      if (StringUtils.isBlank(value)) {
        return null;
      }
      JsonDefaultHandler jsonDefaultHandler = new JsonDefaultHandler();
      new JsonParserImpl().parse(new ByteArrayInputStream(value.getBytes()), jsonDefaultHandler);
      return ObjectBuilder.createObject(resultClass, jsonDefaultHandler.getJsonObject());
    } catch (JsonException e) {
      throw new IllegalStateException("Error creating object from string : " + value, e);
    }
  }

  public static String toJsonString(Object object) {
    if (object == null) {
      return "{}";
    }
    try {
      ByteArrayOutputStream entityStream = new ByteArrayOutputStream();
      JSON_ENTITY_PROVIDER.writeTo(object,
                                   object.getClass(),
                                   object.getClass(),
                                   null,
                                   MediaType.APPLICATION_JSON_TYPE,
                                   null,
                                   entityStream);
      return entityStream.toString(Charset.defaultCharset().name());
    } catch (IOException e) {
      throw new IllegalStateException("Unable to transform object " + object, e);
    }
  }

  public static ActivityManager getActivityManager() {
    if (activityManager == null) {
      activityManager = ExoContainerContext.getService(ActivityManager.class);
    }
    return activityManager;
  }

  public static MetadataService getMetadataService() {
    if (metadataService == null) {
      metadataService = ExoContainerContext.getService(MetadataService.class);
    }
    return metadataService;
  }

  public static IdentityManager getIdentityManager() {
    if (identityManager == null) {
      identityManager = CommonsUtils.getService(IdentityManager.class);
    }
    return identityManager;
  }

  public static SpaceService getSpaceService() {
    if (spaceService == null) {
      spaceService = ExoContainerContext.getService(SpaceService.class);
    }
    return spaceService;
  }

  /**
   * An invitation is expired once the onboarding link validity has passed
   * since it was sent: computed from the enrollment date the row carries,
   * the token itself not being read. A token keeps the validity it was
   * created with, so after a change of the validity the state shown follows
   * the new value until the invitation is sent again
   *
   * @param enrollmentDate the time the onboarding email was sent, in
   *          milliseconds
   * @return true when the link sent then is expired
   */
  public static boolean isEnrollmentExpired(String enrollmentDate) {
    if (!StringUtils.isNumeric(enrollmentDate)) {
      return false;
    }
    try {
      long sentAt = Long.parseLong(enrollmentDate);
      return sentAt + getPasswordRecoveryService().getOnboardingTokenValidity() < System.currentTimeMillis();
    } catch (NumberFormatException e) {
      return false;
    }
  }

  public static PasswordRecoveryService getPasswordRecoveryService() {
    if (passwordRecoveryService == null) {
      passwordRecoveryService = ExoContainerContext.getService(PasswordRecoveryService.class);
    }
    return passwordRecoveryService;
  }

  public static OrganizationService getOrganizationService() {
    if (organizationService == null) {
      organizationService = ExoContainerContext.getService(OrganizationService.class);
    }
    return organizationService;
  }

  public static RelationshipManager getRelationshipManager() {
    if (relationshipManager == null) {
      relationshipManager = ExoContainerContext.getService(RelationshipManager.class);
    }
    return relationshipManager;
  }

  public static List<SiteEntity> buildSiteEntities(List<PortalConfig> sites,
                                                   HttpServletRequest request,
                                                   boolean expandNavigations,
                                                   List<String> visibilityNames,
                                                   boolean excludeEmptyNavigationSites,
                                                   boolean temporalCheck,
                                                   boolean excludeGroupNodesWithoutPageChildNodes,
                                                   boolean sortByDisplayOrder,
                                                   Locale locale) throws Exception {
    List<SiteEntity> siteEntities = new ArrayList<>();
    for (PortalConfig site : sites) {
      if (getUserACL().hasAccessPermission(site,
                                           getCurrentUserIdentity())) {
        siteEntities.add(buildSiteEntity(site,
                                         request,
                                         expandNavigations,
                                         visibilityNames,
                                         excludeEmptyNavigationSites,
                                         temporalCheck,
                                         excludeGroupNodesWithoutPageChildNodes,
                                         locale));
      }
    }
    siteEntities = siteEntities.stream().filter(Objects::nonNull).toList();
    return sortByDisplayOrder ? siteEntities :
                              siteEntities.stream()
                                          .sorted(Comparator.comparing(SiteEntity::getDisplayName,
                                                                       String.CASE_INSENSITIVE_ORDER))
                                          .toList();
  }

  public static SiteEntity buildSiteEntity(PortalConfig site,
                                           HttpServletRequest request,
                                           boolean expandNavigations,
                                           List<String> visibilityNames,
                                           boolean excludeEmptyNavigationSites,
                                           boolean temporalCheck,
                                           boolean excludeGroupNodesWithoutPageChildNodes,
                                           Locale locale) throws Exception {
    if (site == null) {
      return null;
    }
    SiteType siteType = SiteType.valueOf(site.getType().toUpperCase());
    String siteName = site.getName();
    SiteKey siteKey = new SiteKey(siteType, siteName);

    UserPortalConfig userPortalConfig = getUserPortalConfig(request, site, siteType);

    UserNode rootNode = null;
    UserPortal userPortal = null;
    List<UserNodeRestEntity> siteNavigations = null;
    if (userPortalConfig != null) {
      userPortal = userPortalConfig.getUserPortal();
      rootNode = getRootNode(userPortal,
                             siteKey,
                             visibilityNames,
                             temporalCheck);
      if (excludeEmptyNavigationSites
          && (rootNode == null || CollectionUtils.isEmpty(rootNode.getChildren()))) {
        return null;
      }
      siteNavigations = getSiteNavigations(userPortal,
                                           rootNode,
                                           expandNavigations,
                                           excludeGroupNodesWithoutPageChildNodes);
    } else if (excludeEmptyNavigationSites) {
      return null;
    }

    long siteId = Long.parseLong((site.getStorageId().split("_"))[1]);

    String translatedSiteLabel = getTranslatedLabel(SITE_LABEL_FIELD_NAME, siteId, locale);
    String siteLabel = StringUtils.isBlank(translatedSiteLabel) ? getSiteLabel(siteKey, userPortal) : translatedSiteLabel;

    String translateSiteDescription = getTranslatedLabel(SITE_DESCRIPTION_FIELD_NAME, siteId, locale);
    String siteDescription = StringUtils.isBlank(translateSiteDescription) ? getSiteDescription(siteKey, userPortal) :
                                                                           translateSiteDescription;

    boolean canRestore = StringUtils.contains(request.getParameter("expand"), "canRestore")
                         && getUserPortalConfigService().canRestore(site.getType(), site.getName());
    boolean canEdit = getUserACL().hasEditPermission(site, ConversationState.getCurrent().getIdentity());
    return new SiteEntity(siteId,
                          siteType,
                          siteName,
                          siteLabel,
                          siteDescription,
                          site.getIcon(),
                          rootNode == null ? null : new UserNodeRestEntity(rootNode),
                          site.getAccessPermissions(),
                          site.getEditPermission(),
                          site.isDisplayed(),
                          site.getDisplayOrder(),
                          isMetaSite(siteName),
                          siteNavigations,
                          canEdit,
                          canRestore,
                          site.getBannerFileId(),
                          LinkProvider.buildSiteBannerUrl(siteName, site.getBannerFileId()),
                          site.getProperties());
  }

  private static String getSiteDescription(SiteKey siteKey, UserPortal userPortal) {
    return userPortal == null ? null : userPortal.getPortalDescription(siteKey);
  }

  private static String getSiteLabel(SiteKey siteKey, UserPortal userPortal) {
    return userPortal == null ? siteKey.getName() : userPortal.getPortalLabel(siteKey);
  }

  private static UserPortalConfig getUserPortalConfig(HttpServletRequest request,
                                                      PortalConfig portalConfig,
                                                      SiteType siteType) {
    String portalName = siteType == SiteType.PORTAL ? portalConfig.getName() : getUserPortalConfigService().getMetaPortal();
    return getUserPortalConfigService().getUserPortalConfig(portalName,
                                                            request.getRemoteUser());
  }

  private static Map<Long, Long> buildSpacesUnread(String username, String expand) {
    if (StringUtils.isNotBlank(expand) && Arrays.asList(StringUtils.split(expand, ",")).contains(RestProperties.UNREAD)) {
      SpaceWebNotificationService spaceWebNotificationService = ExoContainerContext.getService(SpaceWebNotificationService.class);
      return spaceWebNotificationService.countUnreadItemsBySpace(username);
    } else {
      return Collections.emptyMap();
    }
  }

  private static List<UserNodeRestEntity> getSiteNavigations(UserPortal userPortal,
                                                             UserNode rootNode,
                                                             boolean expandNavigations,
                                                             boolean excludeGroupNodesWithoutPageChildNodes) {
    if (expandNavigations && rootNode != null) {
      List<UserNodeRestEntity> siteNavigations = toUserNodeRestEntity(rootNode.getChildren(),
                                                                      true,
                                                                      getOrganizationService(),
                                                                      getLayoutService(),
                                                                      getUserACL(),
                                                                      userPortal,
                                                                      false);
      if (excludeGroupNodesWithoutPageChildNodes) {
        removeGroupNodesWithoutPageChildNodes(siteNavigations);
      }
      return siteNavigations;
    }
    return Collections.emptyList();
  }

  private static UserNode getRootNode(UserPortal userPortal,
                                      SiteKey siteKey,
                                      List<String> visibilityNames,
                                      boolean temporalCheck) {
    UserNavigation navigation = userPortal.getNavigation(siteKey);
    if (navigation != null) {
      UserNodeFilterConfig.Builder builder = UserNodeFilterConfig.builder();
      builder.withReadCheckNoPage().withVisibility(convertVisibilities(visibilityNames));
      if (temporalCheck) {
        builder.withTemporalCheck();
      }
      return userPortal.getNode(navigation, Scope.ALL, builder.build(), null);
    }
    return null;
  }

  private static UserPortalConfigService getUserPortalConfigService() {
    if (userPortalConfigService == null) {
      userPortalConfigService =
                              ExoContainerContext.getCurrentContainer().getComponentInstanceOfType(UserPortalConfigService.class);
    }
    return userPortalConfigService;
  }

  private static UserACL getUserACL() {
    if (userACL == null) {
      userACL = ExoContainerContext.getCurrentContainer().getComponentInstanceOfType(UserACL.class);
    }
    return userACL;
  }

  private static LayoutService getLayoutService() {
    if (layoutService == null) {
      layoutService = ExoContainerContext.getCurrentContainer().getComponentInstanceOfType(LayoutService.class);
    }
    return layoutService;
  }

  private static SettingService getSettingService() {
    if (settingService == null) {
      settingService = ExoContainerContext.getCurrentContainer().getComponentInstanceOfType(SettingService.class);
    }
    return settingService;
  }

  private static TranslationService getTranslationService() {
    if (translationService == null) {
      translationService = ExoContainerContext.getCurrentContainer().getComponentInstanceOfType(TranslationService.class);
    }
    return translationService;
  }

  private static boolean isMetaSite(String siteName) {
    return getUserPortalConfigService().getMetaPortal().equals(siteName);
  }

  public static String getTranslatedLabel(String fieldName, long siteId, Locale locale) {
    return getTranslationService().getTranslationLabel(SITE_OBJECT_TYPE,
                                                       siteId,
                                                       fieldName,
                                                       locale);

  }

  private static Visibility[] convertVisibilities(List<String> visibilityNames) {
    if (visibilityNames == null) {
      return Visibility.DEFAULT_VISIBILITIES;
    }
    return visibilityNames.stream()
                          .map(visibilityName -> Visibility.valueOf(StringUtils.upperCase(visibilityName)))
                          .toList()
                          .toArray(new Visibility[0]);
  }

  /**
   * It deletes node groups that have no node page in their child tree
   * 
   * @param userNodeList the list to be cleared of empty navigations,
   */
  private static void removeGroupNodesWithoutPageChildNodes(List<UserNodeRestEntity> userNodeList) {
    for (Iterator<UserNodeRestEntity> i = userNodeList.iterator(); i.hasNext();) {
      UserNodeRestEntity userNode = i.next();
      if (userNode.getPageKey() == null && !hasPageChildNode(userNode)) {
        i.remove();
        continue;
      }
      removeGroupNodesWithoutPageChildNodes(userNode.getChildren());
    }
  }

  private static boolean hasPageChildNode(UserNodeRestEntity userNode) {
    if (userNode.getChildren() == null || userNode.getChildren().isEmpty()) {
      return false;
    }
    boolean hasPageChildNode = false;
    for (UserNodeRestEntity node : userNode.getChildren()) {
      if (node.getPageKey() != null) {
        hasPageChildNode = true;
      } else if (node.getChildren() != null && !userNode.getChildren().isEmpty()) {
        hasPageChildNode = hasPageChildNode(node);
      }
      if (hasPageChildNode) {
        break;
      }
    }
    return hasPageChildNode;
  }

  private static boolean isProfilePropertyVisible(String propertyName) {
    ProfilePropertySetting profilePropertySetting = getProfilePropertyService().getProfileSettingByName(propertyName);
    return profilePropertySetting != null
           && (profilePropertySetting.isVisible()
               || !getProfilePropertyService().isPropertySettingHiddenable(profilePropertySetting.getId()));
  }

  private static Locale getLocale() {
    return LocalizationFilter.getCurrentLocale();
  }

  /**
   * A deleted user always renders with the neutral default avatar, and, when
   * the platform anonymizes deleted accounts, with the admin-configured label
   * (resolved against the request locale) in place of any name. The
   * substitution deliberately happens here, per request, and never in the
   * storage/cache layers which are locale-unaware and must stay truthful.
   */
  private static void anonymizeDeletedUser(ProfileEntity userEntity) {
    userEntity.setAvatar(LinkProvider.PROFILE_DEFAULT_AVATAR_URL);
    userEntity.setDefaultAvatar(true);
    if (getSecuritySettingService().isAccountDeletionAnonymizationEnabled()) {
      userEntity.setFullname(getSecuritySettingService().getDeletedUserLabel(getLocale()));
      userEntity.setFirstname(null);
      userEntity.setLastname(null);
      userEntity.setEmail(null);
    }
  }

  /**
   * @return a value changing whenever a setting that decides which profile
   *         properties are answered changes: the property settings and the
   *         fields of the user card. It is taken from a SHA-256 digest of their
   *         values, written in the order of the setting ids, so every server
   *         computes the same one. To fold into the ETag of a cached payload
   *         embedding user profiles.
   */
  public static int getProfileSettingsEtagValue() {
    List<Object> settings = new ArrayList<>();
    getProfilePropertyService().getPropertySettings()
                               .stream()
                               .sorted(Comparator.comparing(ProfilePropertySetting::getId))
                               .forEach(setting -> settings.add(Arrays.asList(setting.getId(),
                                                                              setting.getPropertyName(),
                                                                              setting.getPropertyType(),
                                                                              setting.getParentId(),
                                                                              setting.isVisible(),
                                                                              setting.isActive(),
                                                                              setting.isHiddenbale(),
                                                                              setting.isMultiValued())));
    org.exoplatform.commons.api.settings.data.Scope userCardScope =
                                                                  new org.exoplatform.commons.api.settings.data.Scope(org.exoplatform.commons.api.settings.data.Scope.GLOBAL.getName(),
                                                                                                                      USER_CARD_SETTINGS);
    for (String key : List.of("UserCardFirstFieldSetting",
                              "UserCardSecondFieldSetting",
                              "UserCardThirdFieldSetting",
                              "UserDisplayedPhonePropertySetting",
                              "UserDisplayedEmailPropertySetting")) {
      SettingValue<?> field = getSettingService().get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                      userCardScope,
                                                      key);
      settings.add(field == null ? null : field.getValue());
    }
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return ByteBuffer.wrap(digest.digest(settings.toString().getBytes(StandardCharsets.UTF_8))).getInt();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 algorithm not available", e);
    }
  }

  /**
   * @return a value changing whenever the deleted-users anonymization display
   *         policy changes, to fold into the ETag of any cached payload
   *         embedding user profiles
   */
  public static int getAnonymizationEtagValue() {
    SecuritySettingService securitySettingService = getSecuritySettingService();
    return securitySettingService.isAccountDeletionAnonymizationEnabled() ? 1
                                                                            + securitySettingService.getDeletedUserLabels()
                                                                                                    .hashCode() :
                                                                          0;
  }

  private static SecuritySettingService getSecuritySettingService() {
    return ExoContainerContext.getService(SecuritySettingService.class);
  }

  private static org.exoplatform.services.security.Identity getCurrentUserIdentity() {
    return ConversationState.getCurrent().getIdentity();
  }

  private static String getCurrentUserName() {
    ConversationState conversationState = ConversationState.getCurrent();
    return conversationState == null || conversationState.getIdentity() == null ? null :
                                                                                conversationState.getIdentity().getUserId();
  }

  private static int countUsers(String[] users) {
    return Arrays.stream(users).collect(Collectors.toSet()).size();
  }

  private static ProfilePropertyOptionEntity toProfilePropertyOptionEntity(ProfilePropertyOption profilePropertyOption,
                                                                           Locale locale) {
    if (profilePropertyOption == null) {
      return null;
    }
    String translatedValue =
                           getTranslationService().getTranslationLabelOrDefault(PROFILE_PROPERTY_OBJECT_TYPE,
                                                                                profilePropertyOption.getId(),
                                                                                PROFILE_PROPERTY_FIELD_NAME,
                                                                                locale);
    return new ProfilePropertyOptionEntity(profilePropertyOption.getId(),
                                           profilePropertyOption.getValue(),
                                           translatedValue,
                                           profilePropertyOption.getPropertySettingId());
  }

  private static void populateGeneralFields(SpaceEntity spaceEntity, Space space) {
    spaceEntity.setDisplayName(space.getDisplayName());
    spaceEntity.setLastUpdatedTime(space.getLastUpdatedTime());
    spaceEntity.setCreatedTime(String.valueOf(space.getCreatedTime()));
    spaceEntity.setPrettyName(space.getPrettyName());
    spaceEntity.setGroupId(space.getGroupId());
    spaceEntity.setTemplateId(space.getTemplateId());
    spaceEntity.setCategoryIds(space.getCategoryIds());
    spaceEntity.setSovereign(space.isSovereign());
    spaceEntity.setDescription(StringEscapeUtils.unescapeHtml4(space.getDescription()));
    spaceEntity.setUrl(LinkProvider.getSpaceUri(space.getPrettyName()));
    spaceEntity.setAvatarUrl(space.getAvatarUrl());
    spaceEntity.setBannerUrl(space.getBannerUrl());
    spaceEntity.setVisibility(space.getVisibility());
    spaceEntity.setMembersCount(space.getMembers() == null ? 0 : countUsers(space.getMembers()));
    spaceEntity.setSubscription(space.getRegistration());
  }

  private static void setPublicSiteDetails(SpaceEntity spaceEntity, Space space) {
    if (space.getPublicSiteId() > 0) {
      PortalConfig publicPortalConfig = getLayoutService().getPortalConfig(space.getPublicSiteId());
      if (publicPortalConfig == null || !getUserACL().hasAccessPermission(publicPortalConfig, getCurrentUserIdentity())) {
        spaceEntity.setPublicSiteId(0L);
      } else {
        spaceEntity.setPublicSiteId(space.getPublicSiteId());
        spaceEntity.setPublicSiteVisibility(space.getPublicSiteVisibility());
        spaceEntity.setPublicSiteName(publicPortalConfig.getName());
      }
    } else {
      spaceEntity.setPublicSiteId(0L);
    }
  }

  private static void transformHtmlContent(ActivityEntity activityEntity) {
    HtmlTransformerContext htmlContext = new HtmlTransformerContext(getCurrentUserIdentity(), getLocale());
    activityEntity.setBody(HtmlUtils.transform(activityEntity.getBody(), htmlContext));
    activityEntity.setTitle(HtmlUtils.transform(activityEntity.getTitle(), htmlContext));
    String defaultTitle = MapUtils.getString(activityEntity.getTemplateParams(), DEFAULT_TITLE_PARAM);
    if (StringUtils.isNotBlank(defaultTitle)) {
      activityEntity.getTemplateParams().put(DEFAULT_TITLE_PARAM, HtmlUtils.transform(defaultTitle, htmlContext));
    }
    String comment = MapUtils.getString(activityEntity.getTemplateParams(), COMMENT_PARAM);
    if (StringUtils.isNotBlank(defaultTitle)) {
      activityEntity.getTemplateParams().put(COMMENT_PARAM, HtmlUtils.transform(comment, htmlContext));
    }
  }

  private static boolean isParentSpace(Space space) {
    // one predicate, two callers: the REST builder and the Subspaces List
    // portlet, which decides from it whether it has anything to show
    return ExoContainerContext.getService(SpaceService.class).isParentSpace(space);
  }

}
