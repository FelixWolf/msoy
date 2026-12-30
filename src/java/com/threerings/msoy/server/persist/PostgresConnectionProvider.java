//
// $Id$

package com.threerings.msoy.server.persist;

import java.util.Properties;

import org.postgresql.ds.PGPoolingDataSource;

import com.samskivert.util.Config;
import com.samskivert.util.MissingPropertyException;
import com.samskivert.util.PropertiesUtil;

import com.samskivert.jdbc.DataSourceConnectionProvider;

/**
 * Provides pooled connections to our Postgres database, using separate pools for read-only and
 * read-write connections. They're configured by <code>db.readonly</code> and
 * <code>db.readwrite</code> respectively, both of which inherit from <code>db.default</code>.
 */
public class PostgresConnectionProvider extends DataSourceConnectionProvider
{
    /**
     * @param name identifies the pools, of which only one by the same name may exist.
     */
    public PostgresConnectionProvider (Config config, String name)
    {
        this(createPool(config, name, "readonly"), createPool(config, name, "readwrite"));
    }

    protected PostgresConnectionProvider (PGPoolingDataSource read, PGPoolingDataSource write)
    {
        super("jdbc:postgresql", read, write);
        _read = read;
        _write = write;
    }

    @Override
    public void shutdown ()
    {
        // each of our repositories may tell us to shut down; closing a pool again does nothing
        _read.close();
        _write.close();
    }

    protected static PGPoolingDataSource createPool (Config config, String name, String type)
    {
        String prefix = "db." + type;
        Properties props = config.getSubProperties("db.default");
        config.getSubProperties(prefix, props);

        PGPoolingDataSource pool = new PGPoolingDataSource();
        try {
            pool.setDataSourceName(name + "." + type);
            pool.setServerNames(new String[] { PropertiesUtil.requireProperty(props, "server") });
            pool.setPortNumbers(new int[] {
                Integer.parseInt(PropertiesUtil.requireProperty(props, "port")) });
            pool.setDatabaseName(PropertiesUtil.requireProperty(props, "database"));
            pool.setUser(PropertiesUtil.requireProperty(props, "username"));
            pool.setPassword(PropertiesUtil.requireProperty(props, "password"));
            pool.setMaxConnections(Integer.parseInt(props.getProperty("maxconns", "1")));
        } catch (MissingPropertyException mpe) {
            String key = mpe.getKey();
            throw new MissingPropertyException(key, "Unable to locate required property '" + key +
                "' as 'db.default." + key + "' or '" + prefix + "." + key + "'.");
        }
        return pool;
    }

    protected final PGPoolingDataSource _read, _write;
}
