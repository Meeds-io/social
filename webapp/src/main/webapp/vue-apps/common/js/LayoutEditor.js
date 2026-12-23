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
 * @param {object} component root component of a portlet, once mounted
 * @returns {boolean} whether the portlet is shown in the page or site layout
 *          editor, where it stays visible to be edited
 */
export function isInLayoutEditor(component) {
  // A component showing nothing has a comment for element
  const element = component.$el?.closest ? component.$el : component.$el?.parentElement;
  return !!element?.closest?.('.layout-application[data-storage-id]');
}
