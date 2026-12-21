/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.api.database;

/**
 * This interface is used to read and write to the database.
 *
 * @author kyngs
 */
public interface DatabaseProvider extends ReadDatabaseProvider, WriteDatabaseProvider {

}
