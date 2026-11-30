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
package org.exoplatform.social.rest.impl.space;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.social.core.space.SpaceListAccess;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.rest.entity.CollectionEntity;
import org.exoplatform.social.rest.entity.DataEntity;
import org.exoplatform.social.rest.entity.SpaceEntity;
import org.exoplatform.ws.frameworks.json.impl.JsonGeneratorImpl;

import io.meeds.social.search.model.SearchFieldMatch;
import io.meeds.social.search.model.SearchFieldMatches;

/**
 * The match lines of a listing asked with form-value matches reach only the
 * spaces it returned, under {@code fieldMatches}, in the shape the search card
 * reads ({@code fieldMatches.items[].label}, {@code valueHtml}).
 */
public class SpaceRestFieldMatchesTest {

  private final SearchFieldMatches line = new SearchFieldMatches("fa-list",
                                                                 "Form",
                                                                 List.of(new SearchFieldMatch("Code", "<mark>acme</mark>")),
                                                                 2,
                                                                 "+2 more");

  @Test
  public void onlyTheReturnedSpacesGetTheirLine() throws Exception {
    SpaceListAccess listAccess = mock(SpaceListAccess.class);
    when(listAccess.getFieldMatches()).thenReturn(Map.of("12", line, "99", line));
    DataEntity returned = new SpaceEntity("12").getDataEntity();
    DataEntity withoutLine = new SpaceEntity("13").getDataEntity();
    CollectionEntity collection = new CollectionEntity(List.of(returned, withoutLine), "spaces", 0, 10);

    SpaceRest.addFieldMatches(collection, listAccess);

    assertTrue(returned.get(SpaceEntity.FIELD_MATCHES) instanceof DataEntity);
    assertNull(withoutLine.get(SpaceEntity.FIELD_MATCHES));
    assertEquals(2, collection.getEntities().size());
    JSONObject fieldMatches = new JSONObject(returned.toString()).getJSONObject("fieldMatches");
    assertEquals("fa-list", fieldMatches.getString("icon"));
    assertEquals("Form", fieldMatches.getString("tooltip"));
    assertEquals("Code", fieldMatches.getJSONArray("items").getJSONObject(0).getString("label"));
    assertEquals("<mark>acme</mark>", fieldMatches.getJSONArray("items").getJSONObject(0).getString("valueHtml"));
    assertEquals(2, fieldMatches.getInt("more"));
    assertEquals("+2 more", fieldMatches.getString("moreLabel"));
    assertFalse(new JSONObject(withoutLine.toString()).has("fieldMatches"));
    // the writer of a Map entity in production: ws JsonEntityProvider renders it with createJsonObjectFromMap
    JSONObject written = new JSONObject(new JsonGeneratorImpl().createJsonObjectFromMap(collection).toString());
    JSONObject writtenLine = written.getJSONArray("spaces").getJSONObject(0).getJSONObject("fieldMatches");
    assertEquals("<mark>acme</mark>", writtenLine.getJSONArray("items").getJSONObject(0).getString("valueHtml"));
    assertEquals("Code", writtenLine.getJSONArray("items").getJSONObject(0).getString("label"));
    assertEquals(2, writtenLine.getInt("more"));
    assertFalse(written.getJSONArray("spaces").getJSONObject(1).has("fieldMatches"));
  }

  @Test
  public void anotherListingAddsNothing() {
    @SuppressWarnings("unchecked")
    ListAccess<Space> listAccess = mock(ListAccess.class);
    DataEntity entity = new SpaceEntity("12").getDataEntity();

    SpaceRest.addFieldMatches(new CollectionEntity(List.of(entity), "spaces", 0, 10), listAccess);

    assertNull(entity.get(SpaceEntity.FIELD_MATCHES));
  }

}
