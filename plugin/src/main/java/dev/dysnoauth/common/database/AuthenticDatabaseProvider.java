/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.database;

import dev.dysnoauth.api.database.DatabaseProvider;
import dev.dysnoauth.api.database.connector.DatabaseConnector;
import dev.dysnoauth.common.AuthenticDysnoAuth;

public abstract class AuthenticDatabaseProvider<C extends DatabaseConnector<?, ?>> implements DatabaseProvider {

    protected final C connector;
    protected final AuthenticDysnoAuth<?, ?> plugin;

    protected AuthenticDatabaseProvider(C connector, AuthenticDysnoAuth<?, ?> plugin) {
        this.connector = connector;
        this.plugin = plugin;
    }

    public void validateSchema() {
    }

}
