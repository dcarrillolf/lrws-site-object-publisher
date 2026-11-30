package com.custom.display.page.canonical.seo.config;

import aQute.bnd.annotation.metatype.Meta;

import com.liferay.portal.configuration.metatype.annotations.ExtendedObjectClassDefinition;

@ExtendedObjectClassDefinition(
	category = "pages", scope = ExtendedObjectClassDefinition.Scope.COMPANY
)
@Meta.OCD(
	id = "com.custom.display.page.canonical.seo.config.DisplayPageCanonicalConfiguration",
	name = "Display Page Canonical URL"
)
public interface DisplayPageCanonicalConfiguration {

	@Meta.AD(deflt = "false", name = "Enabled", required = false)
	public boolean enabled();

	@Meta.AD(
		deflt = "",
		description = "Display page URL separators removed from the canonical, hreflang and og:url tags.",
		name = "Friendly URL Separators", required = false
	)
	public String[] friendlyURLSeparators();

}
