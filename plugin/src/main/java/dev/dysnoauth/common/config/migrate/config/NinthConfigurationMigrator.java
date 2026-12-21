/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.config.migrate.config;

import dev.dysnoauth.api.Logger;
import dev.dysnoauth.common.config.ConfigurateHelper;
import dev.dysnoauth.common.config.ConfigurationKeys;
import dev.dysnoauth.common.config.migrate.ConfigurationMigrator;

public class NinthConfigurationMigrator implements ConfigurationMigrator {
    @Override
    public void migrate(ConfigurateHelper helper, Logger logger) {
        String dbType = helper.get(ConfigurationKeys.DATABASE_TYPE);
        if (dbType != null && dbType.startsWith("librelogin-")) {
            helper.set(ConfigurationKeys.DATABASE_TYPE.key(), dbType.replace("librelogin-", "dysnoauth-"));
        }
    }
}
