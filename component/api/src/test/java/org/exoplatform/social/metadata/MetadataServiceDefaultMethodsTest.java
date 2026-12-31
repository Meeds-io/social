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
package org.exoplatform.social.metadata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataObject;

class MetadataServiceDefaultMethodsTest {

  @Test
  void testGetMetadataItemsByObjectsReadsEachObjectOnce() {
    MetadataService otherService = mock(MetadataService.class, CALLS_REAL_METHODS);
    MetadataItem item = new MetadataItem();
    item.setId(1L);
    doReturn(List.of(item)).when(otherService).getMetadataItemsByObject(new MetadataObject("aType", "a"));
    doReturn(Collections.emptyList()).when(otherService).getMetadataItemsByObject(new MetadataObject("aType", "b"));
    doReturn(null).when(otherService).getMetadataItemsByObject(new MetadataObject("aType", "c"));

    Map<String, List<MetadataItem>> metadataItems = otherService.getMetadataItemsByObjects("aType",
                                                                                          Arrays.asList("a", "b", "c", "a"));

    // An object without item is absent from the answer
    assertEquals(Map.of("a", List.of(item)), metadataItems);
    verify(otherService, times(1)).getMetadataItemsByObject(new MetadataObject("aType", "a"));
    assertTrue(otherService.getMetadataItemsByObjects("aType", null).isEmpty());
  }

}
