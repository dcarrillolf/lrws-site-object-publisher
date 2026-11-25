package com.custom.site.fragment.propagation.portlet;

import com.custom.site.fragment.propagation.constants.SiteFragmentPropagationPortletKeys;

import com.liferay.portal.kernel.portlet.bridges.mvc.MVCPortlet;

import jakarta.portlet.Portlet;

import org.osgi.service.component.annotations.Component;

/**
 * Site Administration > Publishing > Fragment Propagation (not available as a
 * widget). The view is view.jsp and every operation is an MVCResourceCommand
 * of this portlet (package portlet.action). There are no REST endpoints.
 *
 * @author Custom
 */
@Component(
	property = {
		"com.liferay.portlet.add-default-resource=true",
		"com.liferay.portlet.css-class-wrapper=site-fragment-propagation-portlet",
		"com.liferay.portlet.display-category=category.hidden",
		"com.liferay.portlet.footer-portlet-javascript=/js/site-fragment-propagation.js",
		"com.liferay.portlet.header-portlet-css=/css/site-fragment-propagation.css",
		"com.liferay.portlet.instanceable=false",
		"jakarta.portlet.display-name=Fragment Propagation",
		"jakarta.portlet.expiration-cache=0",
		"jakarta.portlet.init-param.template-path=/",
		"jakarta.portlet.init-param.view-template=/view.jsp",
		"jakarta.portlet.name=" + SiteFragmentPropagationPortletKeys.SITE_FRAGMENT_PROPAGATION,
		"jakarta.portlet.resource-bundle=content.Language",
		"jakarta.portlet.security-role-ref=administrator",
		"jakarta.portlet.version=4.0"
	},
	service = Portlet.class
)
public class SiteFragmentPropagationPortlet extends MVCPortlet {
}
