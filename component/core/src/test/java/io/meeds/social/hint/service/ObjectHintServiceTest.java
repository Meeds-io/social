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
package io.meeds.social.hint.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.spi.ComponentAdapter;
import org.exoplatform.services.security.Identity;

import io.meeds.social.hint.plugin.ObjectHintPlugin;
import io.meeds.spring.kernel.model.SpringBeanComponentAdapter;

public class ObjectHintServiceTest {

  private static final String   DOCUMENT = "document";

  private static final String   NOTE     = "notes";

  private static final Identity VIEWER   = new Identity("viewer");

  private ExoContainer          previousContainer;

  private List<ComponentAdapter<ObjectHintPlugin>> adapters;

  private ObjectHintService     service;

  @Before
  public void setUp() {
    previousContainer = ExoContainerContext.getCurrentContainerIfPresent();
    ExoContainer container = mock(ExoContainer.class);
    adapters = new ArrayList<>();
    when(container.getComponentAdaptersOfType(ObjectHintPlugin.class)).thenReturn(adapters);
    ExoContainerContext.setCurrentContainer(container);
    service = new ObjectHintService();
  }

  @After
  public void tearDown() {
    ExoContainerContext.setCurrentContainer(previousContainer);
  }

  /** Without any contributor, an object gets no hint: its host shows it as before. */
  @Test
  public void noContributorGivesNoHint() {
    assertEquals(List.of(), service.getHints(DOCUMENT, "f1", VIEWER, Locale.ENGLISH));
  }

  /** Only the contributors of the object's type are asked, with the object, the viewer and the locale. */
  @Test
  public void onlyTheContributorsOfTheTypeAreAsked() {
    ObjectHintPlugin notes = plugin(NOTE, "a note hint");
    ObjectHintPlugin files = plugin(DOCUMENT, "a file hint");
    register(A.class, notes);
    register(B.class, files);

    assertEquals(List.of("a file hint"), service.getHints(DOCUMENT, "f1", VIEWER, Locale.FRENCH));
    verify(notes, never()).getHints(any(), any(), any());
    verify(files).getHints("f1", VIEWER, Locale.FRENCH);
  }

  /** Contributors are asked in their class name order, whatever the registration order. */
  @Test
  public void contributorsAreAskedInClassNameOrder() {
    register(M.class, plugin(DOCUMENT, "second"));
    register(A.class, plugin(DOCUMENT, "first"));

    assertEquals(List.of("first", "second"), service.getHints(DOCUMENT, "f1", VIEWER, Locale.ENGLISH));
  }

  /** A contributor that throws, or answers null, is skipped; the others still answer. */
  @Test
  public void aFailingContributorIsSkipped() {
    ObjectHintPlugin failing = mock(ObjectHintPlugin.class);
    when(failing.getObjectType()).thenReturn(DOCUMENT);
    when(failing.getHints(any(), any(), any())).thenThrow(new IllegalStateException("down"));
    ObjectHintPlugin nullAnswer = mock(ObjectHintPlugin.class);
    when(nullAnswer.getObjectType()).thenReturn(DOCUMENT);
    when(nullAnswer.getHints(any(), any(), any())).thenReturn(null);
    register(A.class, failing);
    register(B.class, nullAnswer);
    register(M.class, plugin(DOCUMENT, "kept"));

    assertEquals(List.of("kept"), service.getHints(DOCUMENT, "f1", VIEWER, Locale.ENGLISH));
  }

  /** A contributor whose type cannot be read is left out. */
  @Test
  public void aContributorWithoutTypeIsLeftOut() {
    ObjectHintPlugin broken = mock(ObjectHintPlugin.class);
    when(broken.getObjectType()).thenThrow(new IllegalStateException("broken"));
    register(A.class, broken);
    register(B.class, plugin(DOCUMENT, "kept"));

    assertEquals(List.of("kept"), service.getHints(DOCUMENT, "f1", VIEWER, Locale.ENGLISH));
  }

  /** Lines are stripped and kept once; blank and null lines are dropped. */
  @Test
  public void linesAreStrippedKeptOnceAndBlankOnesDropped() {
    register(A.class, plugin(DOCUMENT, "  same  ", "", null, "   "));
    register(B.class, plugin(DOCUMENT, "same", "other"));

    assertEquals(List.of("same", "other"), service.getHints(DOCUMENT, "f1", VIEWER, Locale.ENGLISH));
  }

  /** At most MAX_HINTS lines are kept, each cut at MAX_HINT_LENGTH characters. */
  @Test
  public void linesAreCappedAndCut() {
    String[] many = IntStream.range(0, ObjectHintService.MAX_HINTS + 3).mapToObj(i -> "hint " + i).toArray(String[]::new);
    register(A.class, plugin(DOCUMENT, many));
    register(B.class, plugin(DOCUMENT, "x".repeat(ObjectHintService.MAX_HINT_LENGTH + 50)));

    List<String> hints = service.getHints(DOCUMENT, "f1", VIEWER, Locale.ENGLISH);
    assertEquals(Arrays.asList(many).subList(0, ObjectHintService.MAX_HINTS), hints);

    adapters.clear();
    register(A.class, plugin(DOCUMENT, "x".repeat(ObjectHintService.MAX_HINT_LENGTH + 50)));
    hints = service.getHints(DOCUMENT, "f1", VIEWER, Locale.ENGLISH);
    assertEquals(1, hints.size());
    assertEquals(ObjectHintService.MAX_HINT_LENGTH, hints.get(0).length());
  }

  /** A missing type, object id or viewer asks no contributor. */
  @Test
  public void aMissingArgumentAsksNoContributor() {
    ObjectHintPlugin files = plugin(DOCUMENT, "hint");
    register(A.class, files);

    assertTrue(service.getHints(DOCUMENT, "f1", null, Locale.ENGLISH).isEmpty());
    assertTrue(service.getHints(DOCUMENT, " ", VIEWER, Locale.ENGLISH).isEmpty());
    assertTrue(service.getHints(null, "f1", VIEWER, Locale.ENGLISH).isEmpty());
    verify(files, never()).getHints(any(), any(), any());
  }

  @SuppressWarnings({ "unchecked", "rawtypes" })
  private void register(Class<?> beanClass, ObjectHintPlugin plugin) {
    ComponentAdapter<ObjectHintPlugin> adapter = (ComponentAdapter) new SpringBeanComponentAdapter("test",
                                                                                                  beanClass.getName(),
                                                                                                  (Class) beanClass,
                                                                                                  () -> plugin);
    adapters.add(adapter);
  }

  private static ObjectHintPlugin plugin(String objectType, String... hints) {
    ObjectHintPlugin plugin = mock(ObjectHintPlugin.class);
    when(plugin.getObjectType()).thenReturn(objectType);
    when(plugin.getHints(any(), any(), any())).thenReturn(Arrays.asList(hints));
    return plugin;
  }

  /** Bean classes, ordered by their fully qualified names: A, B, M. */
  private static final class A {
  }

  private static final class B {
  }

  private static final class M {
  }

}
