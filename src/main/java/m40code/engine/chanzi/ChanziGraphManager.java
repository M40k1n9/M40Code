package m40code.engine.chanzi;

import lombok.extern.slf4j.Slf4j;
import org.neo4j.dbms.api.DatabaseManagementService;
import org.neo4j.dbms.api.DatabaseManagementServiceBuilder;
import org.neo4j.configuration.GraphDatabaseSettings;
import org.neo4j.graphdb.GraphDatabaseService;

import java.nio.file.Path;

@Slf4j
public class ChanziGraphManager {

    private DatabaseManagementService dbms;
    private GraphDatabaseService graphDb;

    public GraphDatabaseService open(Path dbDir) {
        close();

        log.info("Opening embedded Neo4j at {}", dbDir);
        this.dbms = new DatabaseManagementServiceBuilder(dbDir)
            .setConfig(GraphDatabaseSettings.forbid_shortestpath_common_nodes, false)
            .setConfig(org.neo4j.configuration.GraphDatabaseSettings.pagecache_memory, org.neo4j.io.ByteUnit.mebiBytes(64))
            .build();
        this.graphDb = dbms.database("neo4j");
        return this.graphDb;
    }

    public GraphDatabaseService getGraphDb() {
        return graphDb;
    }

    public void close() {
        if (dbms != null) {
            try {
                dbms.shutdown();
            } catch (Exception e) {
                log.warn("Neo4j shutdown failed: {}", e.getMessage());
            } finally {
                dbms = null;
                graphDb = null;
            }
        }
    }
}
