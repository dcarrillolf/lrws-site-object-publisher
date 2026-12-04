package com.custom.display.page.canonical.seo.manager;

import com.custom.display.page.canonical.seo.config.DisplayPageCanonicalConfiguration;

import com.liferay.layout.display.page.constants.LayoutDisplayPageWebKeys;
import com.liferay.layout.seo.kernel.LayoutSEOLink;
import com.liferay.layout.seo.kernel.LayoutSEOLinkManager;
import com.liferay.portal.configuration.module.configuration.ConfigurationProvider;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.model.Layout;
import com.liferay.portal.kernel.service.ServiceContext;
import com.liferay.portal.kernel.service.ServiceContextThreadLocal;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.ListMergeable;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.kernel.util.Validator;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

@Component(
	property = "service.ranking:Integer=100",
	service = LayoutSEOLinkManager.class
)
public class DisplayPageCanonicalLayoutSEOLinkManager
	implements LayoutSEOLinkManager {

	@Override
	public LayoutSEOLink getCanonicalLayoutSEOLink(
			Layout layout, Locale locale, String canonicalURL,
			ThemeDisplay themeDisplay)
		throws PortalException {

		return _rewrite(
			_layoutSEOLinkManager.getCanonicalLayoutSEOLink(
				layout, locale, canonicalURL, themeDisplay),
			_getFriendlyURLSeparators(layout));
	}

	@Override
	public String getFullPageTitle(
			Layout layout, String portletId, String tilesTitle,
			ListMergeable<String> titleListMergeable,
			ListMergeable<String> subtitleListMergeable, String companyName,
			Locale locale)
		throws PortalException {

		return _layoutSEOLinkManager.getFullPageTitle(
			layout, portletId, tilesTitle, titleListMergeable,
			subtitleListMergeable, companyName, locale);
	}

	@Override
	public List<LayoutSEOLink> getLocalizedLayoutSEOLinks(
			Layout layout, Locale locale, String canonicalURL,
			Set<Locale> availableLocales)
		throws PortalException {

		String[] friendlyURLSeparators = _getFriendlyURLSeparators(layout);

		return _layoutSEOLinkManager.getLocalizedLayoutSEOLinks(
			layout, locale, canonicalURL, availableLocales
		).stream(
		).map(
			layoutSEOLink -> _rewrite(layoutSEOLink, friendlyURLSeparators)
		).toList();
	}

	@Override
	public String getPageTitle(
			Layout layout, String portletId, String tilesTitle,
			ListMergeable<String> titleListMergeable,
			ListMergeable<String> subtitleListMergeable, Locale locale)
		throws PortalException {

		return _layoutSEOLinkManager.getPageTitle(
			layout, portletId, tilesTitle, titleListMergeable,
			subtitleListMergeable, locale);
	}

	@Override
	public String getPageTitleSuffix(Layout layout, String companyName)
		throws PortalException {

		return _layoutSEOLinkManager.getPageTitleSuffix(layout, companyName);
	}

	private String[] _getFriendlyURLSeparators(Layout layout)
		throws PortalException {

		if ((layout == null) || !layout.isTypeAssetDisplay()) {
			return new String[0];
		}

		HttpServletRequest httpServletRequest = _getHttpServletRequest();

		if ((httpServletRequest == null) ||
			(httpServletRequest.getAttribute(
				LayoutDisplayPageWebKeys.LAYOUT_DISPLAY_PAGE_OBJECT_PROVIDER) ==
				null)) {

			return new String[0];
		}

		DisplayPageCanonicalConfiguration displayPageCanonicalConfiguration =
			_configurationProvider.getCompanyConfiguration(
				DisplayPageCanonicalConfiguration.class, layout.getCompanyId());

		if (!displayPageCanonicalConfiguration.enabled()) {
			return new String[0];
		}

		return displayPageCanonicalConfiguration.friendlyURLSeparators();
	}

	private LayoutSEOLink _rewrite(
		LayoutSEOLink layoutSEOLink, String[] friendlyURLSeparators) {

		String href = layoutSEOLink.getHref();

		for (String friendlyURLSeparator : friendlyURLSeparators) {
			if (Validator.isBlank(friendlyURLSeparator)) {
				continue;
			}

			String token = "/" + friendlyURLSeparator + "/";

			if ((href != null) && href.contains(token)) {
				String rewrittenHref = StringUtil.replaceFirst(href, token, "/");

				return new LayoutSEOLink() {
					@Override
					public String getHref() {
						return rewrittenHref;
					}
					@Override
					public String getHrefLang() {
						return layoutSEOLink.getHrefLang();
					}
					@Override
					public Relationship getRelationship() {
						return layoutSEOLink.getRelationship();
					}

				};
			}
		}

		return layoutSEOLink;
	}

	private HttpServletRequest _getHttpServletRequest() {
		ServiceContext serviceContext =
				ServiceContextThreadLocal.getServiceContext();

		if (serviceContext != null) {
			return serviceContext.getRequest();
		}

		return null;
	}

	@Reference
	private ConfigurationProvider _configurationProvider;

	@Reference(
		target = "(component.name=com.liferay.layout.seo.internal.LayoutSEOLinkManagerImpl)"
	)
	private LayoutSEOLinkManager _layoutSEOLinkManager;

}
