/*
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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 * 
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
import ExoDrawer from './components/ExoDrawer.vue';
import PinneableDrawer from './components/PinneableDrawer.vue';
import ConfirmDialog from './components/ConfirmDialog.vue';
import UserAvatarsList from './components/UserAvatarsList.vue';
import UserAvatar from './components/UserAvatar.vue';
import SpaceAvatar from './components/SpaceAvatar.vue';
import IdentitySuggester from './components/ExoIdentitySuggester.vue';
import RichEditor from './components/RichEditor.vue';
import DatePicker from './components/DatePicker.vue';
import TimePicker from './components/TimePicker.vue';
import DateFormat from './components/DateFormat.vue';
import RelativeDateFormat from './components/RelativeDateFormat.vue';
import CompanyLogoPicture from './components/CompanyLogoPicture.vue';
import ExoModal from './components/ExoModal.vue';
import UserAccountConfirmationDialog from './components/UserAccountConfirmationDialog.vue';
import ExtendedTextarea from './components/ExtendedTextarea.vue';
import ExoNotificationAlert from './components/ExoNotificationAlert.vue';
import ExtensionRegistryComponent from './components/ExtensionRegistryComponent.vue';
import ExtensionRegistryComponents from './components/ExtensionRegistryComponents.vue';
import DynamicHTMLElement from './components/DynamicHTMLElement.vue';
import ExoGroupSuggester from './components/ExoGroupSuggester.vue';
import CardCarousel from './components/CardCarousel.vue';
import DrawersOverlay from './components/DrawersOverlay.vue';
import ActivityShareDrawer from './components/ActivityShareDrawer.vue';
import FavoriteButton from './components/FavoriteButton.vue';
import ChangesReminder from './components/ChangesReminder.vue';
import UnreadBadge from './components/UnreadBadge.vue';
import Notifications from './components/Notifications.vue';
import RippleHoverButton from './components/RippleHoverButton.vue';
import AttachmentsDraggableZone from './components/AttachmentsDraggableZone.vue';
import WidgetWrapper from './components/Widget.vue';
import HelpDrawer from './components/HelpDrawer.vue';
import HelpLabel from './components/HelpLabel.vue';
import HelpTooltip from './components/HelpTooltip.vue';
import NumberInput from './components/NumberInput.vue';
import SettingOption from './components/SettingOption.vue';
import SettingRadios from './components/SettingRadios.vue';
import SettingChoice from './components/SettingChoice.vue';
import SettingGroup from './components/SettingGroup.vue';
import LayoutChoice from './components/LayoutChoice.vue';
import CornersInput from './components/CornersInput.vue';
import SuggestedColorInput from './components/SuggestedColorInput.vue';
import ItemLookOptions from './components/ItemLookOptions.vue';
import NumberFormat from './components/NumberFormat.vue';
import PublicWidgetHiddenWarning from './components/PublicWidgetHiddenWarning.vue';
import SerializeDrawer from './components/SerializeDrawer.vue';
import ContentLinkDrawer from './components/ContentLinkDrawer.vue';
import StickyPositionElement from './components/StickyPositionElement.vue';
import FloatingArrowButton from './components/FloatingArrowButton.vue';
import SelectPeriod from './components/SelectPeriod.vue';
import ColorPicker from './components/ColorPicker.vue';
import HideApplicationButton from './components/HideApplicationButton.vue';
import SearchFieldMatches from './components/SearchFieldMatches.vue';

const components = {
  'card-carousel': CardCarousel,
  'exo-user-avatars-list': UserAvatarsList,
  'user-avatars-list': UserAvatarsList,
  // FIXME should be deleted, deprecated, use user-avatar instead
  'exo-user-avatar': UserAvatar,
  // FIXME should be deleted, deprecated, use space-avatar instead
  'exo-space-avatar': SpaceAvatar,
  'user-avatar': UserAvatar,
  'space-avatar': SpaceAvatar,
  'exo-drawer': ExoDrawer,
  'pinneable-drawer': PinneableDrawer,
  'activity-share-drawer': ActivityShareDrawer,
  'drawers-overlay': DrawersOverlay,
  'exo-confirm-dialog': ConfirmDialog,
  'confirm-dialog': ConfirmDialog,
  'exo-identity-suggester': IdentitySuggester,
  'identity-suggester': IdentitySuggester,
  // FIXME should be deleted, deprecated, use rich-editor instead
  'exo-activity-rich-editor': RichEditor,
  'rich-editor': RichEditor,
  'date-picker': DatePicker,
  'time-picker': TimePicker,
  'date-format': DateFormat,
  'relative-date-format': RelativeDateFormat,
  'company-logo-picture': CompanyLogoPicture,
  'exo-modal': ExoModal,
  'user-account-confirmation-dialog': UserAccountConfirmationDialog,
  'extended-textarea': ExtendedTextarea,
  'exo-notification-alert': ExoNotificationAlert,
  'extension-registry-component': ExtensionRegistryComponent,
  'extension-registry-components': ExtensionRegistryComponents,
  'dynamic-html-element': DynamicHTMLElement,
  'exo-group-suggester': ExoGroupSuggester,
  'favorite-button': FavoriteButton,
  'changes-reminder': ChangesReminder,
  'unread-badge': UnreadBadge,
  'alert-notifications': Notifications,
  'ripple-hover-button': RippleHoverButton,
  'attachments-draggable-zone': AttachmentsDraggableZone,
  'widget-wrapper': WidgetWrapper,
  'help-drawer': HelpDrawer,
  'help-label': HelpLabel,
  'help-tooltip': HelpTooltip,
  'number-input': NumberInput,
  'setting-option': SettingOption,
  'setting-radios': SettingRadios,
  'setting-choice': SettingChoice,
  'setting-group': SettingGroup,
  'layout-choice': LayoutChoice,
  'corners-input': CornersInput,
  'suggested-color-input': SuggestedColorInput,
  'item-look-options': ItemLookOptions,
  'number-format': NumberFormat,
  'public-widget-hidden-warning': PublicWidgetHiddenWarning,
  'serialize-drawer': SerializeDrawer,
  'content-link-drawer': ContentLinkDrawer,
  'sticky-position-element': StickyPositionElement,
  'floating-arrow-button': FloatingArrowButton,
  'select-period': SelectPeriod,
  'color-picker': ColorPicker,
  'hide-application-button': HideApplicationButton,
  'search-field-matches': SearchFieldMatches,
};

for (const key in components) {
  Vue.component(key, components[key]);
}

document.addEventListener('readystatechange', function (event){
  if (!eXo.env.portal.onLoad) {
    return;
  }
  if (event.target.readyState === 'interactive') {
    if (eXo.developing) {
      // eslint-disable-next-line no-console
      console.warn('Document "interactive" loading started, load deferred applications');
    }
    eXo.env.portal.onLoadCalled = true;
    eXo.env.portal.onLoad();
  } else if (event.target.readyState === 'complete') {
    if (!eXo.env.portal.onLoadCalled) {
      eXo.env.portal.onLoadCalled = true;
      eXo.env.portal.onLoad();
    }
  }
}, false);


Vue.prototype.$applicationLoaded = function() {
  this.$root.$emit('application-loaded');
  document.dispatchEvent(new CustomEvent('vue-app-loading-end', {detail: {
    appName: this.appName,
    time: Date.now(),
  }}));
};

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
const LAYOUT_EDITOR_APPLICATION_SELECTOR = '.layout-application[data-storage-id]';

/**
 * Shows or hides the window a Vue application renders in, so that a widget
 * with nothing to display leaves no empty cell — and no column gap — behind.
 *
 * A widget never hides itself in the layout editor: there the window is the
 * editor's own application cell, and an administrator who has just dropped the
 * portlet on a page must still be able to select and remove it. What keeps an
 * empty cell reachable there is not one mechanism but two, so both are worth
 * testing: in a Flex or SidebarCell section in desktop display mode the editor
 * draws its own 'no content' band carrying the application's title
 * (Application.vue displayNoContent), and in a Grid section — the common case —
 * in either display mode, the cell keeps its own area and hovering it opens the
 * application menu (Cell.vue -> hoveredParentId -> Application.vue
 * hoverGridCell). A Flex or SidebarCell section in mobile display mode has
 * neither: the band and the dynamic cell's own min-height are both desktop-only
 * and the hover is skipped for dynamic sections. That corner is the editor's own mobile
 * degradation — several of its application controls are desktop-gated — and it
 * is still an improvement on hiding the element outright.
 *
 * @param {boolean} visible whether the window must be shown
 * @param {object} element the application element, defaulting to the calling
 *        application's root element
 * @returns {void}
 */
Vue.prototype.$updateApplicationVisibility = function(visible, element) {
  if (!element) {
    element = this?.$root?.$el;
  }
  if (!element?.className?.includes?.('PORTLET-FRAGMENT')) {
    element = element?.parentElement;
  }
  if (element?.parentElement) {
    const applicationElement = element.closest?.('.PORTLET-FRAGMENT')?.parentElement;
    if (visible) {
      applicationElement?.classList?.remove?.('hidden');
      delete applicationElement?.dataset?.hiddenByApplication;
    } else if (!applicationElement?.matches?.(LAYOUT_EDITOR_APPLICATION_SELECTOR)) {
      applicationElement?.classList?.add?.('hidden');
      if (applicationElement?.dataset) {
        applicationElement.dataset.hiddenByApplication = 'true';
      }
    }
    updateSectionVisibility(applicationElement);
  }
};

/**
 * Hides the page section of an application once every application it holds is
 * hidden, so that the section's own margins leave no empty band behind, and
 * shows it again as soon as one of them is shown. Only the section is hidden,
 * never a cell: the cells of a section are placed on its grid, and hiding one
 * would move the next ones.
 *
 * The section is hidden by an inline style and marked with the
 * data-hidden-with-applications attribute, which the page layout's styles read
 * to give the page's margins to the first and last sections shown: the layout
 * renders the section's classes from its breakpoint, and a re-render on resize
 * would drop a class added here, while it leaves the style property and the
 * attribute it doesn't render.
 *
 * An application hidden here is marked with the data-hidden-by-application
 * attribute, next to its hidden class: the page layout also adds hidden to an
 * application that renders nothing, and only the mark makes a section a
 * candidate. Once a section holds a marked application, every other one counts
 * as hidden when it carries hidden or is not displayed at the current width,
 * such as one the page editor hides on mobile or on desktop (its
 * hidden-sm-and-down or hidden-md-and-up class), so whether the section is
 * shown depends on the width: it is evaluated again on a resize, see
 * updateSectionsVisibility. A section is evaluated only when one of its
 * applications calls $updateApplicationVisibility and after a resize: an
 * application the layout hides later for want of content leaves the band until
 * then, the layout signalling nothing when it does. A section holding no marked
 * application is left as the page layout renders it, by its own rules (for a
 * Flex section on mobile, DynamicSection isHiddenOnMobile; a Grid section,
 * FixedSection, has no such rule). The page editor's sections are never
 * evaluated.
 *
 * @param {object} applicationElement the element of an application of the section
 * @returns {void}
 */
function updateSectionVisibility(applicationElement) {
  const section = applicationElement?.closest?.('.layout-section');
  if (!section || applicationElement.matches(LAYOUT_EDITOR_APPLICATION_SELECTOR)) {
    return;
  }
  const applications = Array.from(section.querySelectorAll('.layout-application'));
  const allHidden = applications.some(application => application.dataset.hiddenByApplication)
    && applications.every(application => application.classList.contains('hidden')
      || window.getComputedStyle(application).display === 'none');
  if (allHidden && !section.dataset.hiddenWithApplications) {
    section.style.setProperty('display', 'none', 'important');
    section.dataset.hiddenWithApplications = 'true';
  } else if (!allHidden && section.dataset.hiddenWithApplications) {
    section.style.removeProperty('display');
    delete section.dataset.hiddenWithApplications;
  }
}

/**
 * Evaluates again, once a resize settles, every section that holds an
 * application marked as hidden here or that was hidden with its applications: an
 * application hidden on mobile or on desktop is displayed or not depending on
 * the width, and a breakpoint crossed (a tablet rotated, a window resized)
 * changes whether the section has anything left to show.
 *
 * @returns {void}
 */
function updateSectionsVisibility() {
  const sections = new Set(document.querySelectorAll('.layout-section[data-hidden-with-applications]'));
  document.querySelectorAll('.layout-section .layout-application[data-hidden-by-application]')
    .forEach(application => sections.add(application.closest('.layout-section')));
  sections.forEach(section => updateSectionVisibility(section.querySelector('.layout-application')));
}

let sectionsVisibilityTimeout;
window.addEventListener('resize', () => {
  window.clearTimeout(sectionsVisibilityTimeout);
  sectionsVisibilityTimeout = window.setTimeout(updateSectionsVisibility, 200);
});

Vue.createApp = function(params, el, appName) {
  const element = typeof el === 'string' ?
    (document.querySelector(`body ${el}`) || document.querySelector(el))
    : el;
  if (element) {
    if (!params.data) {
      params.data = {};
    } else if (typeof params.data === 'function') {
      params.data = params.data();
    }
    params.data.appName = appName || element.id;
    // an application not adapted to dark keeps its light display whatever the page's mode: listed by name, or
    // mounted inside a block that keeps it; its drawers, dialogs and menus follow it (ExoDrawer, ExoModal, detach)
    params.data.lightOnly = !!(eXo.env.portal.lightOnlyVueApps?.includes(params.data.appName)
      || element.closest?.('[data-display-mode="light"]:not(html)'));
    document.dispatchEvent(new CustomEvent('vue-app-loading-start', {detail: {
      appName: params.data.appName,
      time: Date.now(),
    }}));
    const vueApp = new Vue(params);
    vueApp.$root.$on('alert-message', (message, type, linkCallback, linkIcon, linkTooltip) => {
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {
        alertType: type,
        alertMessage: message,
        alertLinkCallback: linkCallback,
        alertLinkIcon: linkIcon,
        alertLinkTooltip: linkTooltip,
      }}));
    });
    vueApp.$root.$on('alert-message-html', (message, type, linkCallback, linkIcon, linkTooltip) => {
      document.dispatchEvent(new CustomEvent('alert-message-html', {detail: {
        alertType: type,
        alertMessage: message,
        alertLinkCallback: linkCallback,
        alertLinkIcon: linkIcon,
        alertLinkTooltip: linkTooltip,
      }}));
    });
    vueApp.$root.$on('alert-message-html-confeti', (message, type, linkCallback, linkIcon, linkTooltip) => {
      document.dispatchEvent(new CustomEvent('alert-message-html-confeti', {detail: {
        alertType: type,
        alertMessage: message,
        alertLinkCallback: linkCallback,
        alertLinkIcon: linkIcon,
        alertLinkTooltip: linkTooltip,
      }}));
    });
    vueApp.$root.$on('close-alert-message', () => {
      document.dispatchEvent(new CustomEvent('close-alert-message'));
    });
    vueApp.$mount(element);
    // Vue 2 replaces the mount element by the app's root: the attribute is written on the root once mounted
    if (params.data.lightOnly) {
      vueApp.$el?.setAttribute?.('data-display-mode', 'light');
    }
    return vueApp;
  } else {
    // eslint-disable-next-line no-console
    console.warn(`Can't mount ${el} application because DOM element doesn't exist'`);
  }
};

Vue.startApp = function(jsModule, methodName, params) {
  window.require([jsModule], app => {
    if (methodName) {
      app[methodName](params);
    }
  });
};

Vue.directive('cacheable', {
  bind(el, binding, vnode) {
    const appId = el.id;

    const mountApplication = function() {
      const cachedAppElement = document.querySelector(`#UIPortalApplication #${appId}`);
      if (cachedAppElement) {
        cachedAppElement.parentElement.replaceChild(vnode.componentInstance.$root.$el, cachedAppElement);
      } else {
        // eslint-disable-next-line no-console
        console.warn(`Application with identifier ${appId} was not found in page`);
      }
    };

    vnode.componentInstance.$root.$once('application-mount', automaticMount => {
      if (automaticMount) {
        // eslint-disable-next-line no-console
        console.warn(`It seems that ${el.id} didn't stopped displaying top bar loading`);
      }
      mountApplication();
    });

    vnode.componentInstance.$root.$on('application-loaded', () => {
      vnode.componentInstance.$root.$vuetify.rtl = eXo.env.portal.orientation === 'rtl';
      vnode.componentInstance.$root.$emit('application-mount');
    });
  },
  inserted(el, binding, vnode) {
    // Wait at maximum 3 seconds to refresh DOM with real application
    // If the application didn't emitted the event 'application-loaded' yet
    // To avoid having for a long time a static content only
    // In addition, by using '$root.$once', we 're sure that the real application
    // is mounted only once
    window.setTimeout(() => {
      vnode.componentInstance.$root.$emit('application-mount', true);
    }, 10000);
  },
});

Vue.directive('draggable', {
  bind(el, binding) {
    let counter = 0;
    const enabled = binding?.value;
    if (enabled) {
      ['drag', 'dragstart', 'dragend', 'dragover', 'dragenter', 'dragleave', 'drop'].forEach((event) => {
        el.addEventListener(event, (e) => {
          if (e?.dataTransfer) {
            e.preventDefault();
            e.stopPropagation();
          }
        });
      });
      ['dragenter', 'dragstart'].forEach((event) => {
        el.addEventListener(event, (e) => {
          if (e?.dataTransfer && e?.dataTransfer?.types?.find?.(f => f === 'Files' || f.includes('image/'))) {
            counter++;
            document.dispatchEvent(new CustomEvent('attachments-show-drop-zone'));
          }
        });
      });
      ['dragleave', 'dragend'].forEach((event) => {
        el.addEventListener(event, (e) => {
          if (e?.dataTransfer) {
            counter--;
            if (counter === 0) {
              document.dispatchEvent(new CustomEvent('attachments-hide-drop-zone'));
            }
          }
        });
      });
      el.addEventListener('drop', (e) => {
        if (e?.dataTransfer) {
          counter--;
          if (counter === 0) {
            document.dispatchEvent(new CustomEvent('attachments-drop-files',{detail: e?.dataTransfer.files || []}));
            document.dispatchEvent(new CustomEvent('attachments-hide-drop-zone'));
          }
        }
      });
    }
  }
});
