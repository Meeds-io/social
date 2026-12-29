/*
  This file is part of the Meeds project (https://meeds.io/).
  Copyright (C) 2022 Meeds Association contact@meeds.io
  This program is free software; you can redistribute it and/or
  modify it under the terms of the GNU Lesser General Public
  License as published by the Free Software Foundation; either
  version 3 of the License, or (at your option) any later version.
  This program is distributed in the hope that it will be useful,
  but WITHOUT ANY WARRANTY; without even the implied warranty of
  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
  Lesser General Public License for more details.
  You should have received a copy of the GNU Lesser General Public License
  along with this program; if not, write to the Free Software Foundation,
  Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
*/

import TopBarNavigationMenu from './components/TopBarNavigationMenu.vue';
import NavigationMenuItem from './components/NavigationMenuItem.vue';
import NavigationMenuSubItem from './components/NavigationMenuSubItem.vue';
import NavigationMenuColumns from './components/NavigationMenuColumns.vue';
import NavigationMenuCard from './components/NavigationMenuCard.vue';
import NavigationMobileMenuItem from './components/mobile/NavigationMobileMenuItem.vue';
import NavigationMobileMenuSubItem from './components/mobile/NavigationMobileMenuSubItem.vue';
import NavigationMobileMenuButton from './components/mobile/NavigationMobileMenuButton.vue';
import NavigationMobileMenuButtonEntry from './components/mobile/NavigationMobileMenuButtonEntry.vue';
import TopBarNavigationEntryIcon from './components/TopBarNavigationEntryIcon.vue';
import TopBarNavigationMenuSettingsDrawer from './components/TopBarNavigationMenuSettingsDrawer.vue';
import TopBarNavigationMenuSettingsChoice from './components/TopBarNavigationMenuSettingsChoice.vue';
import TopBarNavigationMenuColumnsDrawer from './components/TopBarNavigationMenuColumnsDrawer.vue';
import TopBarNavigationMenuCardForm from './components/TopBarNavigationMenuCardForm.vue';

const components = {
  'top-bar-navigation-menu': TopBarNavigationMenu,
  'navigation-menu-item': NavigationMenuItem,
  'navigation-menu-sub-item': NavigationMenuSubItem,
  'navigation-mobile-menu-item': NavigationMobileMenuItem,
  'navigation-mobile-menu-sub-item': NavigationMobileMenuSubItem,
  'navigation-mobile-menu-button': NavigationMobileMenuButton,
  'navigation-mobile-menu-button-entry': NavigationMobileMenuButtonEntry,
  'top-bar-navigation-entry-icon': TopBarNavigationEntryIcon,
  'top-bar-navigation-menu-settings-drawer': TopBarNavigationMenuSettingsDrawer,
  'top-bar-navigation-menu-settings-choice': TopBarNavigationMenuSettingsChoice,
  'navigation-menu-columns': NavigationMenuColumns,
  'navigation-menu-card': NavigationMenuCard,
  'top-bar-navigation-menu-columns-drawer': TopBarNavigationMenuColumnsDrawer,
  'top-bar-navigation-menu-card-form': TopBarNavigationMenuCardForm,
};

for (const key in components) {
  Vue.component(key, components[key]);
}
