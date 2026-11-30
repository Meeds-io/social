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
package org.exoplatform.social.core.space;

import static org.exoplatform.social.core.space.SpaceListAccessType.ACCESSIBLE;
import static org.exoplatform.social.core.space.SpaceListAccessType.ACCESSIBLE_FILTER;
import static org.exoplatform.social.core.space.SpaceListAccessType.ALL;
import static org.exoplatform.social.core.space.SpaceListAccessType.*;
import static org.exoplatform.social.core.space.SpaceListAccessType.VISIBLE;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.application.localization.LocalizationFilter;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;
import org.exoplatform.social.core.jpa.storage.SpaceStorage;
import org.exoplatform.social.core.space.model.Space;

import io.meeds.social.search.SpaceSearchConnector;
import io.meeds.social.search.model.SpaceSearchFilter;
import io.meeds.social.search.model.SearchFieldMatches;
import io.meeds.social.search.model.SearchMatchRequest;
import io.meeds.social.search.model.SearchMatches;
import io.meeds.social.search.model.SpaceSearchResult;
import io.meeds.social.search.service.SearchMatchService;
import io.meeds.social.space.constant.SpaceMembershipStatus;
import io.meeds.social.space.template.service.SpaceTemplateService;

public class SpaceListAccess implements ListAccess<Space> {

  /** The unified-search content type of spaces, as the Spaces connector declares it. */
  public static final String   SPACE_CONTENT_TYPE      = "space";

  /** The page size the contributions are collected for when the size is read before any page. */
  static final int             DEFAULT_COLLECT_LIMIT   = 10;

  private SpaceTemplateService spaceTemplateService;

  private SpaceStorage         spaceStorage;

  private SpaceSearchConnector spaceSearchConnector;

  private String               userId;

  /**
   * The visited profile id, used while getting list of common spaces between
   * two users.
   */
  private String               otherUserId;

  private SpaceFilter          spaceFilter;

  SpaceListAccessType          type;

  /**
   * The spaces a search contributor found by their form values, collected once
   * for this instance, so that {@link #load(int, int)} and {@link #getSize()}
   * share one call; null until collected.
   */
  private SearchMatches        searchMatches;

  private SearchMatchService   searchMatchService;

  public SpaceListAccess(SpaceStorage spaceStorage,
                         SpaceSearchConnector spaceSearchConnector,
                         SpaceTemplateService spaceTemplateService,
                         String userId,
                         SpaceFilter spaceFilter,
                         SpaceListAccessType type) {
    this.spaceStorage = spaceStorage;
    this.spaceSearchConnector = spaceSearchConnector;
    this.spaceTemplateService = spaceTemplateService;
    this.userId = StringUtils.firstNonBlank(userId, IdentityConstants.ANONIM);
    this.spaceFilter = spaceFilter;
    this.type = type;
  }

  public SpaceListAccess(SpaceStorage spaceStorage,
                         SpaceSearchConnector spaceSearchConnector,
                         String userId,
                         SpaceFilter spaceFilter,
                         SpaceListAccessType type) {
    this.spaceStorage = spaceStorage;
    this.spaceSearchConnector = spaceSearchConnector;
    this.userId = userId;
    this.spaceFilter = spaceFilter;
    this.type = type;
  }

  public SpaceListAccess(SpaceStorage spaceStorage,
                         SpaceSearchConnector spaceSearchConnector,
                         SpaceListAccessType type) {
    this.spaceStorage = spaceStorage;
    this.spaceSearchConnector = spaceSearchConnector;
    this.spaceFilter = new SpaceFilter();
    this.type = type;
  }

  public SpaceListAccess(SpaceStorage spaceStorage,
                         SpaceSearchConnector spaceSearchConnector,
                         String userId,
                         SpaceListAccessType type) {
    this.spaceStorage = spaceStorage;
    this.spaceSearchConnector = spaceSearchConnector;
    this.userId = userId;
    this.spaceFilter = new SpaceFilter();
    this.type = type;
  }

  public SpaceListAccess(SpaceStorage spaceStorage,
                         SpaceSearchConnector spaceSearchConnector,
                         SpaceTemplateService spaceTemplateService,
                         String userId,
                         SpaceListAccessType type) {
    this.spaceStorage = spaceStorage;
    this.spaceSearchConnector = spaceSearchConnector;
    this.spaceTemplateService = spaceTemplateService;
    this.userId = userId;
    this.spaceFilter = new SpaceFilter();
    this.type = type;
  }

  public SpaceListAccess(SpaceStorage spaceStorage,
                         SpaceSearchConnector spaceSearchConnector,
                         SpaceTemplateService spaceTemplateService,
                         SpaceFilter spaceFilter,
                         SpaceListAccessType type) {
    this.spaceStorage = spaceStorage;
    this.spaceSearchConnector = spaceSearchConnector;
    this.spaceTemplateService = spaceTemplateService;
    this.spaceFilter = spaceFilter;
    this.type = type;
  }

  public SpaceListAccess(SpaceStorage spaceStorage,
                         SpaceSearchConnector spaceSearchConnector,
                         SpaceListAccessType type,
                         String userId,
                         String otherUserId) {
    this.spaceStorage = spaceStorage;
    this.spaceSearchConnector = spaceSearchConnector;
    this.otherUserId = otherUserId;
    this.userId = userId;
    this.type = type;
    this.spaceFilter = new SpaceFilter();
  }

  /**
   * The number of spaces of this listing. On the search index, it counts the
   * same query as {@link #load(int, int)}, contributed ids included; when the
   * size is read before any page, the contributions are collected for a page
   * of {@value #DEFAULT_COLLECT_LIMIT}.
   *
   * @return the number of spaces
   */
  @Override
  public int getSize() {
    SpaceFilter filter = getSpaceFilter();
    if (filter != null && userId != null && StringUtils.isBlank(filter.getRemoteId())) {
      filter.setRemoteId(userId);
    }

    SpaceSearchFilter searchFilter = getSpaceSearchFilter(DEFAULT_COLLECT_LIMIT);
    if (searchFilter != null) {
      return spaceSearchConnector.count(searchFilter);
    } else {
      switch (type) {
      case ALL:
        return spaceStorage.getAllSpacesCount();
      case ALL_FILTER:
        return spaceStorage.getAllSpacesByFilterCount(filter);
      case ACCESSIBLE:
        return spaceStorage.getAccessibleSpacesCount(userId);
      case ACCESSIBLE_FILTER:
        return spaceStorage.getAccessibleSpacesByFilterCount(userId, filter);
      case INVITED:
        return spaceStorage.getInvitedSpacesCount(userId);
      case INVITED_FILTER:
        return spaceStorage.getInvitedSpacesByFilterCount(userId, filter);
      case PENDING:
        return spaceStorage.getPendingSpacesCount(userId);
      case PENDING_FILTER:
        return spaceStorage.getPendingSpacesByFilterCount(userId, filter);
      case MEMBER:
        return spaceStorage.getMemberSpacesCount(userId);
      case MEMBER_FILTER:
        return spaceStorage.getMemberSpacesByFilterCount(userId, filter);
      case FAVORITE_FILTER:
        return spaceStorage.getFavoriteSpacesByFilterCount(userId, filter);
      case MANAGER:
        return spaceStorage.getManagerSpacesCount(userId);
      case MANAGER_FILTER:
        return spaceStorage.getManagerSpacesByFilterCount(userId, filter);
      case VISIBLE:
        return spaceStorage.getVisibleSpacesCount(userId, filter);
      case LASTEST_ACCESSED:
        return spaceStorage.getLastAccessedSpaceCount(filter);
      case PENDING_REQUESTS:
        return spaceStorage.countPendingSpaceRequestsToManage(userId);
      case COMMON:
        return spaceStorage.countCommonSpaces(userId, otherUserId);
      default:
        return 0;
      }
    }
  }

  /**
   * One page of this listing. On the search index, the contributions, when
   * the listing asks for them, are collected once for {@code offset + limit}
   * results and kept for {@link #getSize()}.
   *
   * @param offset the first space
   * @param limit the number of spaces
   * @return the spaces, never null
   */
  @Override
  public Space[] load(int offset, int limit) { // NOSONAR
    SpaceFilter filter = getSpaceFilter();
    if (filter != null && StringUtils.isBlank(filter.getRemoteId())) {
      filter.setRemoteId(userId);
    }
    List<Space> listSpaces = null;
    SpaceSearchFilter searchFilter = getSpaceSearchFilter((int) Math.min((long) Math.max(offset, 0) + Math.max(limit, 0),
                                                                         Integer.MAX_VALUE));
    if (searchFilter != null) {
      List<SpaceSearchResult> spaces = spaceSearchConnector.search(searchFilter, offset, limit);
      listSpaces = spaces.stream()
                         .map(SpaceSearchResult::getId)
                         .map(spaceStorage::getSpaceById)
                         .filter(Objects::nonNull)
                         .toList();
    } else {
      switch (type) {
      case ALL:
        listSpaces = spaceStorage.getSpaces(offset, limit);
        break;
      case ALL_FILTER:
        listSpaces = spaceStorage.getSpacesByFilter(this.getSpaceFilter(), offset, limit);
        break;
      case ACCESSIBLE:
        listSpaces = spaceStorage.getAccessibleSpaces(this.userId, offset, limit);
        break;
      case ACCESSIBLE_FILTER:
        listSpaces = spaceStorage.getAccessibleSpacesByFilter(this.userId, this.getSpaceFilter(), offset, limit);
        break;
      case INVITED:
        listSpaces = spaceStorage.getInvitedSpaces(this.userId, offset, limit);
        break;
      case INVITED_FILTER:
        listSpaces = spaceStorage.getInvitedSpacesByFilter(this.userId, this.getSpaceFilter(), offset, limit);
        break;
      case PENDING:
        listSpaces = spaceStorage.getPendingSpaces(this.userId, offset, limit);
        break;
      case PENDING_FILTER:
        listSpaces = spaceStorage.getPendingSpacesByFilter(this.userId, this.getSpaceFilter(), offset, limit);
        break;
      case MEMBER:
        listSpaces = spaceStorage.getMemberSpaces(this.userId, offset, limit);
        break;
      case MEMBER_FILTER:
        listSpaces = spaceStorage.getMemberSpacesByFilter(this.userId, this.getSpaceFilter(), offset, limit);
        break;
      case FAVORITE_FILTER:
        listSpaces = spaceStorage.getFavoriteSpacesByFilter(this.userId, this.getSpaceFilter(), offset, limit);
        break;
      case MANAGER:
        listSpaces = spaceStorage.getManagerSpaces(this.userId, offset, limit);
        break;
      case MANAGER_FILTER:
        listSpaces = spaceStorage.getManagerSpacesByFilter(this.userId, this.getSpaceFilter(), offset, limit);
        break;
      case VISIBLE:
        listSpaces = spaceStorage.getVisibleSpaces(this.userId, this.getSpaceFilter(), offset, limit);
        break;
      case LASTEST_ACCESSED:
        listSpaces = spaceStorage.getLastAccessedSpace(this.getSpaceFilter(), offset, limit);
        break;
      case COMMON:
        listSpaces = spaceStorage.getCommonSpaces(this.userId, this.otherUserId, offset, limit);
        break;
      case PENDING_REQUESTS: {
        // The computing of spaces content is done here to use cached
        // spaceStorage
        // to retrieve contents
        List<Space> pendingSpaceRequestsToManage = spaceStorage.getPendingSpaceRequestsToManage(userId, offset, limit);
        listSpaces = pendingSpaceRequestsToManage.stream().map(space -> {
          Space storedSpace = spaceStorage.getSpaceById(space.getSpaceId());
          storedSpace.setPendingUsers(space.getPendingUsers());
          return storedSpace;
        }).toList();
      }
        break;
      }
    }
    return listSpaces == null ? new Space[0] : listSpaces.toArray(new Space[listSpaces.size()]);
  }

  /**
   * What matched in the form values of each space a search contributor found,
   * per space id, for the spaces this listing returns; empty when the listing
   * collected none.
   *
   * @return the match lines, per space id, never null
   */
  public Map<String, SearchFieldMatches> getFieldMatches() {
    return searchMatches == null || searchMatches.matches() == null ? Map.of() : searchMatches.matches();
  }

  /**
   * The search index filter of this listing, or null when the listing runs on
   * the database. On the visible-spaces listing asked for form-value matches,
   * it carries the space ids a search contributor found, collected once.
   *
   * @param collectLimit the number of results the contributors are asked for
   *          when they are not collected yet
   * @return the filter, or null
   */
  private SpaceSearchFilter getSpaceSearchFilter(int collectLimit) {
    SpaceFilter filter = getSpaceFilter();
    if (filter == null || !spaceSearchConnector.isEnabled()) {
      return null;
    }
    String username = StringUtils.firstNonBlank(userId, filter.getRemoteId());
    if (username == null) {
      return null;
    }
    SpaceMembershipStatus statusType = getUnifiedSearchStatusType(filter.getStatus());
    if (filter.isUnifiedSearch()
        && (type == ALL_FILTER
            || type == MEMBER_FILTER
            || type == MANAGER_FILTER
            || type == ALL
            || type == ACCESSIBLE_FILTER
            || type == ACCESSIBLE
            || type == VISIBLE
            || statusType != null)) {
      return new SpaceSearchFilter(username,
                                   filter.getIdentityId(),
                                   filter.getTemplateIds(),
                                   filter.getManagingTemplateIds(),
                                   filter.getCategoryIds(),
                                   filter.getExcludedCategoryIds(),
                                   filter.getSpaceNameSearchCondition(),
                                   filter.isFavorite(),
                                   filter.getTagNames(),
                                   statusType,
                                   filter.getRegistration(),
                                   filter.getVisibility(),
                                   filter.isSortingEmpty() ? null : filter.getSorting().sortBy.getFieldName(),
                                   filter.isSortingEmpty() ? null : filter.getSorting().orderBy.name().toLowerCase(),
                                   collectSearchMatches(filter, collectLimit).ids());
    } else {
      return null;
    }
  }

  /**
   * Asks the search contributors once, for this instance, for the spaces whose
   * form values match the name condition. Only the visible-spaces listing asks,
   * only when the filter asks for form-value matches, and only with the name
   * condition as processed for the search index: a condition the processing
   * empties (a lone {@code ~} word, for instance) asks nothing. The viewer is
   * the authenticated session's identity, never a parameter; with none
   * matching this listing's user, nothing is asked.
   *
   * The contributors are asked for the page's end ({@code offset + limit}),
   * capped at {@link SearchMatchService#MAX_CONTRIBUTED}, the most ids the
   * service keeps: a client-chosen offset never sizes a contributor's search.
   * The contributed set therefore depends on the page asked, so offset paging
   * is not stable with form-value matches: a caller grows the limit instead.
   *
   * @param filter the listing's filter
   * @param limit the page's end, the number of results the contributors are
   *          asked for before the cap
   * @return the collected answer, {@link SearchMatches#EMPTY} when nothing is
   *         asked
   */
  private SearchMatches collectSearchMatches(SpaceFilter filter, int limit) {
    if (searchMatches != null) {
      return searchMatches;
    }
    searchMatches = SearchMatches.EMPTY;
    if (type != VISIBLE || !filter.isFieldMatches() || StringUtils.isBlank(filter.getSpaceNameSearchCondition())) {
      return searchMatches;
    }
    Identity viewer = getViewer();
    SearchMatchService service = getSearchMatchService();
    if (viewer == null || service == null) {
      return searchMatches;
    }
    Locale locale = LocalizationFilter.getCurrentLocale();
    SearchMatchRequest request = new SearchMatchRequest(viewer,
                                                        filter.getSpaceNameSearchCondition(),
                                                        List.of(),
                                                        Math.min(Math.max(limit, 1), SearchMatchService.MAX_CONTRIBUTED),
                                                        locale == null ? Locale.ENGLISH : locale);
    searchMatches = service.collect(SPACE_CONTENT_TYPE, request, List.of());
    return searchMatches;
  }

  /**
   * The authenticated session's identity, when it is this listing's user.
   *
   * @return the viewer, or null
   */
  private Identity getViewer() {
    ConversationState state = ConversationState.getCurrent();
    Identity identity = state == null ? null : state.getIdentity();
    if (identity == null || userId == null || !StringUtils.equals(identity.getUserId(), userId)) {
      return null;
    }
    return identity;
  }

  /**
   * The search-match service, looked up once.
   *
   * @return the service, or null when the container holds none
   */
  private SearchMatchService getSearchMatchService() {
    if (searchMatchService == null) {
      searchMatchService = ExoContainerContext.getService(SearchMatchService.class);
    }
    return searchMatchService;
  }

  private SpaceFilter getSpaceFilter() {
    if (spaceFilter != null
        && spaceTemplateService != null
        && spaceFilter.getManagingTemplateIds() == null
        && (userId != null || spaceFilter.getRemoteId() != null)) {
      spaceFilter.setManagingTemplateIds(spaceTemplateService.getManagingSpaceTemplates(StringUtils.firstNonBlank(userId,
                                                                                                                  spaceFilter.getRemoteId())));
    }
    if (spaceFilter != null && spaceTemplateService != null) {
      if (spaceFilter.isOnlyParentSpaces()) {
        spaceFilter.setTemplateIds(spaceTemplateService.getTemplateIdsAllowingSubspaces());
      } else if (!CollectionUtils.isEmpty(spaceFilter.getSubspaceTemplateIds())) {
        spaceFilter.setTemplateIds(spaceTemplateService.getParentSpaceTemplateIds(spaceFilter.getSubspaceTemplateIds(), userId));
      }
    }
    return spaceFilter;
  }

  private SpaceMembershipStatus getUnifiedSearchStatusType(SpaceMembershipStatus spaceMembershipStatus) {
    return switch (type) {
    case MEMBER_FILTER, FAVORITE_FILTER:
      yield SpaceMembershipStatus.MEMBER;
    case MANAGER_FILTER:
      yield SpaceMembershipStatus.MANAGER;
    case INVITED_FILTER:
      yield SpaceMembershipStatus.INVITED;
    case PENDING_FILTER:
      yield SpaceMembershipStatus.PENDING;
    default:
      if (spaceMembershipStatus == null) {
        yield null;
      } else {
        yield switch (spaceMembershipStatus) {
        case MEMBER:
          yield SpaceMembershipStatus.MEMBER;
        case MANAGER:
          yield SpaceMembershipStatus.MANAGER;
        case INVITED:
          yield SpaceMembershipStatus.INVITED;
        case PENDING:
          yield SpaceMembershipStatus.PENDING;
        case PUBLISHER:
          yield SpaceMembershipStatus.PUBLISHER;
        case REDACTOR:
          yield SpaceMembershipStatus.REDACTOR;
        default:
          yield null;
        };
      }
    };
  }
}
