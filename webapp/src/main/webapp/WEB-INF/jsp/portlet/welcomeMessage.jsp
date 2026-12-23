<%@ page import="org.apache.commons.text.StringEscapeUtils" %>
<%@ page import="io.meeds.social.portlet.WelcomeMessagePortlet" %>
<%@ page import="io.meeds.social.util.JsonUtils" %>
<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<portlet:defineObjects />
<portlet:actionURL var="saveSettingsUrl" />
<portlet:resourceURL var="settingsUrl" />
<%!
  private static String scriptString(Object value) {
    return value == null ? "null" : "'" + StringEscapeUtils.escapeEcmaScript(String.valueOf(value)).replace("<", "\\u003c") + "'";
  }
%>
<%
  String appId = "welcomeMessage" + renderRequest.getWindowID();
  String settings = JsonUtils.toJsonString(WelcomeMessagePortlet.getWindowSettings(renderRequest.getPreferences(), request.getRemoteUser()));
  boolean canEdit = Boolean.TRUE.equals(request.getAttribute("canEdit"));
  boolean allowHiding = Boolean.TRUE.equals(request.getAttribute("allowHiding"));
  boolean hidden = Boolean.TRUE.equals(request.getAttribute("hidden"));
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application v-application--is-ltr theme--light"
    id="<%=appId%>">
    <script type="text/javascript">
      require(['PORTLET/social/WelcomeMessage'], app => app.init(<%=scriptString(appId)%>, {
        name: <%=scriptString(request.getAttribute("settingName"))%>,
        settings: JSON.parse(<%=scriptString(settings)%>),
        user: {
          firstName: <%=scriptString(request.getAttribute("firstName"))%>,
          fullName: <%=scriptString(request.getAttribute("fullName"))%>,
          avatarUrl: <%=scriptString(request.getAttribute("avatarUrl"))%>,
        },
        canEdit: <%=canEdit%>,
        allowHiding: <%=allowHiding%>,
        hidden: <%=hidden%>,
        saveSettingsUrl: <%=scriptString(saveSettingsUrl)%>,
        settingsUrl: <%=scriptString(settingsUrl)%>,
      }));
    </script>
  </div>
</div>
