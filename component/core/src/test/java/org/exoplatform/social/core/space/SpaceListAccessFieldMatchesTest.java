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
package org.exoplatform.social.core.space;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.jpa.storage.SpaceStorage;

import io.meeds.social.search.SpaceSearchConnector;
import io.meeds.social.search.model.SearchFieldMatch;
import io.meeds.social.search.model.SearchFieldMatches;
import io.meeds.social.search.model.SearchMatchRequest;
import io.meeds.social.search.model.SearchMatches;
import io.meeds.social.search.model.SpaceSearchFilter;
import io.meeds.social.search.service.SearchMatchService;

/**
 * The visible-spaces listing asks the search contributors once, with the name
 * condition as processed for the search index, for the session's own viewer,
 * and only when the filter asks for form-value matches.
 */
public class SpaceListAccessFieldMatchesTest {

  private static final String       VIEWER = "viewer";

  private ExoContainer              previousContainer;

  private ConversationState         previousState;

  private SearchMatchService        searchMatchService;

  private SpaceSearchConnector      connector;

  private SpaceStorage              spaceStorage;

  private final SearchFieldMatches  line   = new SearchFieldMatches("fa-list",
                                                                    "Form",
                                                                    List.of(new SearchFieldMatch("Code", "<mark>acme</mark>")),
                                                                    0,
                                                                    null);

  @Before
  public void setUp() {
    previousContainer = ExoContainerContext.getCurrentContainerIfPresent();
    previousState = ConversationState.getCurrent();
    ExoContainer container = mock(ExoContainer.class);
    searchMatchService = mock(SearchMatchService.class);
    when(container.getComponentInstanceOfType(SearchMatchService.class)).thenReturn(searchMatchService);
    ExoContainerContext.setCurrentContainer(container);
    ConversationState.setCurrent(new ConversationState(new Identity(VIEWER)));
    when(searchMatchService.collect(eq(SpaceListAccess.SPACE_CONTENT_TYPE), any(), any()))
                                                                                      .thenReturn(new SearchMatches(List.of("12"),
                                                                                                                    Map.of("12", line)));
    connector = mock(SpaceSearchConnector.class);
    when(connector.isEnabled()).thenReturn(true);
    when(connector.search(any(), anyLong(), anyLong())).thenReturn(List.of());
    spaceStorage = mock(SpaceStorage.class);
  }

  @After
  public void tearDown() {
    ConversationState.setCurrent(previousState);
    ExoContainerContext.setCurrentContainer(previousContainer);
  }

  @Test
  public void loadAndSizeShareOneCollectAndTheIdsReachTheIndexFilter() {
    SpaceListAccess listAccess = listAccess(filter("acme", true), SpaceListAccessType.VISIBLE);

    listAccess.load(20, 10);
    listAccess.getSize();

    ArgumentCaptor<SearchMatchRequest> request = ArgumentCaptor.forClass(SearchMatchRequest.class);
    verify(searchMatchService, times(1)).collect(eq(SpaceListAccess.SPACE_CONTENT_TYPE), request.capture(), eq(List.of()));
    assertEquals("acme", request.getValue().term());
    assertEquals(30, request.getValue().limit());
    assertEquals(VIEWER, request.getValue().viewer().getUserId());
    assertTrue(request.getValue().spaceIds().isEmpty());
    ArgumentCaptor<SpaceSearchFilter> searchFilter = ArgumentCaptor.forClass(SpaceSearchFilter.class);
    verify(connector).search(searchFilter.capture(), eq(20L), eq(10L));
    assertEquals(List.of("12"), searchFilter.getValue().getContributedIds());
    verify(connector).count(searchFilter.capture());
    assertEquals(List.of("12"), searchFilter.getValue().getContributedIds());
    assertSame(line, listAccess.getFieldMatches().get("12"));
  }

  @Test
  public void theSizeReadFirstCollectsForTheDefaultPage() {
    SpaceListAccess listAccess = listAccess(filter("acme", true), SpaceListAccessType.VISIBLE);

    listAccess.getSize();

    ArgumentCaptor<SearchMatchRequest> request = ArgumentCaptor.forClass(SearchMatchRequest.class);
    verify(searchMatchService).collect(any(), request.capture(), any());
    assertEquals(SpaceListAccess.DEFAULT_COLLECT_LIMIT, request.getValue().limit());
  }

  @Test
  public void aLargeOffsetNeverSizesTheContributorsSearch() {
    SpaceListAccess listAccess = listAccess(filter("acme", true), SpaceListAccessType.VISIBLE);

    listAccess.load(2000000000, 10);

    ArgumentCaptor<SearchMatchRequest> request = ArgumentCaptor.forClass(SearchMatchRequest.class);
    verify(searchMatchService).collect(any(), request.capture(), any());
    assertEquals(SearchMatchService.MAX_CONTRIBUTED, request.getValue().limit());
  }

  /**
   * The security pin of the processed condition: {@code ~acme} leaves no name
   * condition once processed for the index, so nothing is asked and no line
   * comes back
   */
  @Test
  public void aConditionTheProcessingEmptiesAsksNothing() {
    SpaceListAccess listAccess = listAccess(filter("~acme", true), SpaceListAccessType.VISIBLE);

    listAccess.load(0, 10);
    listAccess.getSize();

    verify(searchMatchService, never()).collect(any(), any(), any());
    assertTrue(listAccess.getFieldMatches().isEmpty());
  }

  /**
   * The same pin on the search index path: with a tag selected, the listing
   * runs on the index even when {@code ~acme} leaves no name condition, and
   * the processed condition still keeps the contributors from being asked
   * with an empty term
   */
  @Test
  public void aConditionTheProcessingEmptiesAsksNothingOnTheIndexPath() {
    SpaceFilter filter = filter("~acme", true);
    filter.setTagNames(List.of("tagged"));
    SpaceListAccess listAccess = listAccess(filter, SpaceListAccessType.VISIBLE);

    listAccess.load(0, 10);
    listAccess.getSize();

    verify(connector).search(any(), eq(0L), eq(10L));
    verify(searchMatchService, never()).collect(any(), any(), any());
    assertTrue(listAccess.getFieldMatches().isEmpty());
  }

  @Test
  public void withoutTheFlagNothingIsAsked() {
    SpaceListAccess listAccess = listAccess(filter("acme", false), SpaceListAccessType.VISIBLE);

    listAccess.load(0, 10);

    verify(searchMatchService, never()).collect(any(), any(), any());
    ArgumentCaptor<SpaceSearchFilter> searchFilter = ArgumentCaptor.forClass(SpaceSearchFilter.class);
    verify(connector).search(searchFilter.capture(), anyLong(), anyLong());
    assertTrue(searchFilter.getValue().getContributedIds().isEmpty());
  }

  @Test
  public void onlyTheVisibleListingAsks() {
    for (SpaceListAccessType type : List.of(SpaceListAccessType.ACCESSIBLE_FILTER,
                                            SpaceListAccessType.MEMBER_FILTER,
                                            SpaceListAccessType.ALL_FILTER)) {
      listAccess(filter("acme", true), type).load(0, 10);
    }
    verify(searchMatchService, never()).collect(any(), any(), any());
  }

  @Test
  public void aSessionOfAnotherUserAsksNothing() {
    ConversationState.setCurrent(new ConversationState(new Identity("someoneElse")));

    listAccess(filter("acme", true), SpaceListAccessType.VISIBLE).load(0, 10);
    ConversationState.setCurrent(null);
    listAccess(filter("acme", true), SpaceListAccessType.VISIBLE).load(0, 10);

    verify(searchMatchService, never()).collect(any(), any(), any());
  }

  private SpaceListAccess listAccess(SpaceFilter filter, SpaceListAccessType type) {
    return new SpaceListAccess(spaceStorage, connector, VIEWER, filter, type);
  }

  private static SpaceFilter filter(String condition, boolean fieldMatches) {
    SpaceFilter filter = new SpaceFilter();
    filter.setSpaceNameSearchCondition(condition);
    filter.setFieldMatches(fieldMatches);
    return filter;
  }

}
