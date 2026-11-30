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
package io.meeds.social.search.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.spi.ComponentAdapter;
import org.exoplatform.services.security.Identity;

import io.meeds.social.search.model.SearchFieldMatch;
import io.meeds.social.search.model.SearchFieldMatches;
import io.meeds.social.search.model.SearchMatchRequest;
import io.meeds.social.search.model.SearchMatches;
import io.meeds.social.search.plugin.SearchMatchPlugin;
import io.meeds.spring.kernel.model.SpringBeanComponentAdapter;

public class SearchMatchServiceTest {

  private static final String      NOTES   = "notes";

  private static final String      SPACE   = "space";

  private static final SearchMatchRequest REQUEST = new SearchMatchRequest(new Identity("viewer"),
                                                                           "acme",
                                                                           List.of(),
                                                                           10,
                                                                           Locale.ENGLISH);

  private ExoContainer             previousContainer;

  private ExoContainer             container;

  private List<ComponentAdapter<SearchMatchPlugin>> adapters;

  private SearchMatchService       service;

  @Before
  public void setUp() {
    previousContainer = ExoContainerContext.getCurrentContainerIfPresent();
    container = mock(ExoContainer.class);
    adapters = new ArrayList<>();
    when(container.getComponentAdaptersOfType(SearchMatchPlugin.class)).thenReturn(adapters);
    ExoContainerContext.setCurrentContainer(container);
    service = new SearchMatchService();
  }

  @After
  public void tearDown() {
    ExoContainerContext.setCurrentContainer(previousContainer);
  }

  @Test
  public void contributorsAreCalledInClassNameOrderWhateverTheRegistrationOrder() {
    register(F.class, plugin(NOTES, answer("3"), "3"));
    register(A.class, plugin(NOTES, answer("1", "2"), "1"));
    register(M.class, plugin(NOTES, answer("2", "4"), "2"));

    SearchMatches result = service.collect(NOTES, REQUEST, List.of());

    assertEquals(List.of("1", "2", "3", "4"), result.ids());
  }

  @Test
  public void onlyTheContributorsOfTheContentTypeAreCalled() {
    SearchMatchPlugin spacePlugin = plugin(SPACE, answer("9"), null);
    register(A.class, spacePlugin);
    register(B.class, plugin(NOTES, answer("1"), null));

    SearchMatches result = service.collect(NOTES, REQUEST, List.of());

    assertEquals(List.of("1"), result.ids());
    verify(spacePlugin, never()).search(any());
  }

  @Test
  public void legacyContributorsComeAfterTheNewOnesInTheGivenOrder() {
    register(Z.class, plugin(NOTES, answer("1"), null));
    SearchMatchPlugin legacyB = plugin(NOTES, answer("3", "1"), null);
    SearchMatchPlugin legacyA = plugin(NOTES, answer("2"), null);

    SearchMatches result = service.collect(NOTES, REQUEST, List.of(legacyB, legacyA));

    assertEquals(List.of("1", "3", "2"), result.ids());
  }

  @Test
  public void eachIdIsKeptOnceWithItsFirstLine() {
    SearchFieldMatches first = line("first");
    SearchFieldMatches second = line("second");
    register(A.class, plugin(NOTES, new SearchMatches(List.of("1"), Map.of("1", first)), null));
    register(B.class, plugin(NOTES, new SearchMatches(List.of("1", "2"), Map.of("1", second, "2", second)), null));

    SearchMatches result = service.collect(NOTES, REQUEST, List.of());

    assertEquals(List.of("1", "2"), result.ids());
    assertSame(first, result.matches().get("1"));
    assertSame(second, result.matches().get("2"));
  }

  @Test
  public void aLaterLineNeverReplacesTheFirstContributorsAbsentLine() {
    register(A.class, plugin(NOTES, answer("1"), null));
    register(B.class, plugin(NOTES, new SearchMatches(List.of("1"), Map.of("1", line("later"))), null));

    SearchMatches result = service.collect(NOTES, REQUEST, List.of());

    assertEquals(List.of("1"), result.ids());
    assertTrue(result.matches().isEmpty());
  }

  /**
   * A contributor whose add-on context failed throws when it is instantiated:
   * it is skipped, and the search goes on with the others
   */
  @Test
  public void aContributorThatCannotBeInstantiatedIsSkipped() {
    @SuppressWarnings({ "unchecked", "rawtypes" })
    ComponentAdapter<SearchMatchPlugin> broken = (ComponentAdapter) new SpringBeanComponentAdapter("test",
                                                                                                  A.class.getName(),
                                                                                                  (Class) A.class,
                                                                                                  () -> {
                                                                                                    throw new IllegalStateException("context down");
                                                                                                  });
    adapters.add(broken);
    register(B.class, plugin(NOTES, answer("2"), null));

    SearchMatches result = service.collect(NOTES, REQUEST, List.of(plugin(NOTES, answer("3"), null)));

    assertEquals(List.of("2", "3"), result.ids());
  }

  @Test
  public void theMergedIdsAreCappedAcrossContributors() {
    List<String> manyIds = IntStream.range(0, SearchMatchService.MAX_CONTRIBUTED - 1).mapToObj(String::valueOf).toList();
    register(A.class, plugin(NOTES, new SearchMatches(manyIds, Map.of()), null));
    SearchMatchPlugin late = plugin(NOTES, answer("a", "b", "c"), null);
    register(B.class, late);

    SearchMatches result = service.collect(NOTES, REQUEST, List.of());

    assertEquals(SearchMatchService.MAX_CONTRIBUTED, result.ids().size());
    assertEquals("a", result.ids().get(SearchMatchService.MAX_CONTRIBUTED - 1));
    assertTrue(!result.ids().contains("b"));
  }

  @Test
  public void aFailingContributorIsSkipped() {
    SearchMatchPlugin failing = mock(SearchMatchPlugin.class);
    when(failing.getContentType()).thenReturn(NOTES);
    when(failing.search(any())).thenThrow(new IllegalStateException("backend down"));
    SearchMatchPlugin noType = mock(SearchMatchPlugin.class);
    when(noType.getContentType()).thenThrow(new IllegalStateException("broken"));
    register(A.class, failing);
    register(B.class, noType);
    register(C.class, plugin(NOTES, answer("1"), null));
    SearchMatchPlugin failingLegacy = mock(SearchMatchPlugin.class);
    when(failingLegacy.search(any())).thenThrow(new IllegalStateException("legacy down"));

    SearchMatches result = service.collect(NOTES, REQUEST, List.of(failingLegacy));

    assertEquals(List.of("1"), result.ids());
    verify(noType, never()).search(any());
  }

  @Test
  public void aContributorThatAnswersNullIsSkipped() {
    register(A.class, plugin(NOTES, null, null));
    register(B.class, plugin(NOTES, new SearchMatches(null, null), null));
    register(C.class, plugin(NOTES, answer("1"), null));

    assertEquals(List.of("1"), service.collect(NOTES, REQUEST, List.of()).ids());
  }

  /**
   * The security test of the id grammar: an id a contributor forges with a
   * quote, a space or past 64 characters never reaches the host's request.
   */
  @Test
  public void anIdOutsideTheGrammarNeverReachesTheHost() {
    String quote = "1\"}],\"should\":[{\"match_all\":{}}]";
    String space = "1 2";
    String tooLong = "a".repeat(65);
    String longest = "b".repeat(64);
    SearchFieldMatches forgedLine = line("forged");
    register(A.class,
             plugin(NOTES,
                    new SearchMatches(List.of(quote, space, tooLong, "", longest, "abc-12"),
                                      Map.of(quote, forgedLine, space, forgedLine, tooLong, forgedLine)),
                    null));
    SearchMatchPlugin legacy = plugin(NOTES, answer("x\"y", "ok"), null);

    SearchMatches result = service.collect(NOTES, REQUEST, List.of(legacy));

    assertEquals(List.of(longest, "abc-12", "ok"), result.ids());
    assertTrue(result.matches().isEmpty());
  }

  @Test
  public void aBlankContentTypeOrNoRequestGivesEmpty() {
    SearchMatchPlugin plugin = plugin(NOTES, answer("1"), null);
    register(A.class, plugin);

    assertSame(SearchMatches.EMPTY, service.collect(" ", REQUEST, List.of(plugin)));
    assertSame(SearchMatches.EMPTY, service.collect(NOTES, null, List.of(plugin)));
    verify(plugin, never()).search(any());
  }

  @Test
  public void noContributorAndNoLegacyGivesEmpty() {
    assertSame(SearchMatches.EMPTY, service.collect(NOTES, REQUEST, List.of()));
    assertSame(SearchMatches.EMPTY, service.collect(NOTES, REQUEST, null));
  }

  @Test
  public void withNoContributorRegisteredOnlyTheLegacyContributorsAnswer() {
    SearchMatches result = service.collect(NOTES, REQUEST, List.of(plugin(NOTES, answer("7"), null)));

    assertEquals(List.of("7"), result.ids());
  }

  @Test
  public void theRequestReachesTheContributorAsGiven() {
    SearchMatchPlugin plugin = plugin(NOTES, answer("1"), null);
    register(A.class, plugin);

    service.collect(NOTES, REQUEST, List.of());

    verify(plugin).search(REQUEST);
  }

  /**
   * Registers a contributor as the Kernel-Spring bridge does: the adapter's key
   * and implementation are the bean's class, and its bean name is that class's
   * name, never the Spring bean name.
   */
  @SuppressWarnings({ "unchecked", "rawtypes" })
  private void register(Class<?> beanClass, SearchMatchPlugin plugin) {
    ComponentAdapter<SearchMatchPlugin> adapter = (ComponentAdapter) new SpringBeanComponentAdapter("test",
                                                                                                   beanClass.getName(),
                                                                                                   (Class) beanClass,
                                                                                                   () -> plugin);
    adapters.add(adapter);
  }

  /** Bean classes, ordered by their fully qualified names: A, B, C, F, M, Z. */
  private static final class A {
  }

  private static final class B {
  }

  private static final class C {
  }

  private static final class F {
  }

  private static final class M {
  }

  private static final class Z {
  }

  private static SearchMatchPlugin plugin(String contentType, SearchMatches answer, String lineFor) {
    SearchMatchPlugin plugin = mock(SearchMatchPlugin.class);
    when(plugin.getContentType()).thenReturn(contentType);
    SearchMatches withLine = answer;
    if (answer != null && lineFor != null) {
      withLine = new SearchMatches(answer.ids(), Map.of(lineFor, line(lineFor)));
    }
    when(plugin.search(any())).thenReturn(withLine);
    return plugin;
  }

  private static SearchMatches answer(String... ids) {
    return new SearchMatches(List.of(ids), Map.of());
  }

  private static SearchFieldMatches line(String value) {
    return new SearchFieldMatches("fa-list", "Form", List.of(new SearchFieldMatch("Field", value)), 0, null);
  }

}
