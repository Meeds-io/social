/*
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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */

/**
 * The element the layout, section and site-layout editors install a portlet's
 * content into: a '.layout-application' carrying the edited container's storage
 * id (Meeds-io/layout -> vue-app/common-layout/components/content/container/Application.vue).
 * Five elements in that repo carry the 'layout-application' class and it is the
 * only one to carry the attribute too — the live-page renderer (page-layout),
 * the portlet editor's preview, the portlet instance viewer and the editor's
 * own 'Edit application' dialog (common-layout/components/dialog/EditPortletDialog.vue)
 * set none. The dialog is the one deliberate exclusion: its whole content is
 * the portlet rendered in EDIT mode, where a widget that hides itself leaves a
 * legitimately empty dialog rather than an unreachable cell. It is unreachable
 * today anyway — the dialog opens only for a portlet declaring an EDIT mode,
 * which no self-hiding widget does.
 *
 * It is also where the editor hangs the application's own hover menu, so hiding
 * it removes the portlet from the editor together with the menu that moves,
 * configures and deletes it.
 */
export const LAYOUT_EDITOR_APPLICATION_SELECTOR = '.layout-application[data-storage-id]';

/**
 * @param {object} component root component of a portlet, once mounted
 * @returns {boolean} whether the portlet is shown in the page or site layout
 *          editor, where it stays visible to be edited
 */
export function isInLayoutEditor(component) {
  // A component showing nothing has a comment for element
  const element = component.$el?.closest ? component.$el : component.$el?.parentElement;
  return !!element?.closest?.(LAYOUT_EDITOR_APPLICATION_SELECTOR);
}
