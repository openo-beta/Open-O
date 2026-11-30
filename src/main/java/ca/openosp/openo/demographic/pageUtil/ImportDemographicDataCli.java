/**
 * Copyright (c) 2001-2002. Department of Family Medicine, McMaster University. All Rights Reserved.
 * This software is published under the GPL GNU General Public License.
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA 02111-1307, USA.
 */

package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.OscarProperties;
import ca.openosp.openo.PMmodule.dao.ProviderDao;
import ca.openosp.openo.commn.model.Provider;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.MiscUtils;
import ca.openosp.openo.utility.SpringUtils;
import com.opensymphony.xwork2.ActionContext;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.config.Configurator;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Command-line runner for ImportDemographicDataAction42Action.
 *
 * Requires that oscar.properties is on the classpath (sets DOCUMENT_DIR and DB connection info).
 *
 * Usage:
 *   java ca.openosp.openo.demographic.pageUtil.ImportDemographicDataCli \
 *     --input <path> --provider <providerNo> [options]
 *
 * Options:
 *   --input <path>        XML file, ZIP file, or directory of patient XML files (required)
 *   --provider <no>       Provider number performing the import (required)
 *   --program <id>        Program ID to associate with imported patients (default: 0)
 *   --timeshift <days>    Shift appointment/note dates by N days (default: 0)
 *   --no-match-providers  Disable provider name matching (default: matching enabled)
 *   --help                Print this help and exit
 *
 * Progress and diagnostics go through log4j2. log4j2.xml defaults the root level to
 * ${env:LOG_VERBOSITY:-error}, so this class raises its own logger to INFO unless
 * LOG_VERBOSITY says otherwise: set LOG_VERBOSITY=debug for a chattier run, or
 * LOG_VERBOSITY=error to silence everything but failures.
 * The input path and the import warnings can hold patient names, so they are printed to the
 * console only and never logged.
 */
public class ImportDemographicDataCli {

    private static final Logger logger = MiscUtils.getLogger();

    public static void main(String[] args) throws Exception {
        configureLogging();

        String inputPathStr = null;
        String providerNo = null;
        String programId = "0";
        int timeshiftInDays = 0;
        boolean matchProviderNames = true;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--input":
                    inputPathStr = args[++i];
                    break;
                case "--provider":
                    providerNo = args[++i];
                    break;
                case "--program":
                    programId = args[++i];
                    break;
                case "--timeshift":
                    timeshiftInDays = Integer.parseInt(args[++i]);
                    break;
                case "--no-match-providers":
                    matchProviderNames = false;
                    break;
                case "--help":
                    printUsage();
                    return;
                default:
                    logger.error("Unknown argument: {}", args[i]);
                    printUsage();
                    System.exit(1);
            }
        }

        if (inputPathStr == null || providerNo == null) {
            logger.error("--input and --provider are required.");
            printUsage();
            System.exit(1);
        }

        Path inputPath = Paths.get(inputPathStr).toAbsolutePath();
        if (!Files.exists(inputPath)) {
            System.err.println("Error: input path does not exist: " + inputPath);
            System.exit(1);
        }

        // OscarProperties singleton loads oscar_mcmaster.properties (dev defaults) at class-init time.
        // Override with oscar.properties from the classpath so the real DB credentials are used.
        loadOscarProperties();

        // Bootstrap Spring — oscar.properties must be on the classpath.
        ClassPathXmlApplicationContext ctx = new ClassPathXmlApplicationContext("applicationContext.xml");
        SpringUtils.setBeanFactory(ctx);

        // Load the provider performing the import.
        ProviderDao providerDao = SpringUtils.getBean(ProviderDao.class);
        Provider provider = providerDao.getProvider(providerNo);
        if (provider == null) {
            logger.error("Provider not found: {}", providerNo);
            ctx.close();
            System.exit(1);
        }

        LoggedInInfo loggedInInfo = new LoggedInInfo();
        loggedInInfo.setLoggedInProvider(provider);
        loggedInInfo.setInitiatingCode(ImportDemographicDataCli.class.getName());

        System.out.println("Importing " + inputPath);
        logger.info("Importing (provider={} program={} timeshift={} matchProviders={})",
                providerNo, programId, timeshiftInDays, matchProviderNames);

        // the import is a Struts2 action that reads the web request when it is created;
        // an empty Struts2 context gives it no request instead of failing outside the web server
        ActionContext.of().bind();
        ImportDemographicDataAction42Action action = new ImportDemographicDataAction42Action();
        ImportDemographicDataAction42Action.ImportResult result = action.importFromPath(
                loggedInInfo, inputPath, providerNo, programId, matchProviderNames, timeshiftInDays);

        if (!result.warnings.isEmpty()) {
            System.out.println("\n=== WARNINGS ===");
            for (String warning : result.warnings) {
                System.out.println("  " + warning);
            }
        }

        logger.info("Import log written to: {}", result.importLogPath);
        logger.info("Done. {} warning(s).", result.warnings.size());

        ctx.close();
    }

    /**
     * The shared log4j2.xml pins the root level to ${env:LOG_VERBOSITY:-error}, which would drop
     * this CLI's progress output. Raise our own logger to INFO when the operator hasn't asked for
     * a specific verbosity.
     */
    private static void configureLogging() {
        if (System.getenv("LOG_VERBOSITY") != null) {
            return;
        }
        Configurator.setLevel(logger.getName(), Level.INFO);
    }

    private static void loadOscarProperties() {
        // The -Doscar_override_properties system property is the standard override mechanism.
        // If the user set it explicitly, OscarProperties already handles it — nothing to do.
        if (System.getProperty("oscar_override_properties") != null) {
            return;
        }
        // Otherwise, look for oscar.properties on the classpath (e.g. from the config dir the
        // user added to -cp) and merge it into the singleton so Spring gets the right DB URL.
        URL url = ImportDemographicDataCli.class.getResource("/oscar-0-SNAPSHOT.properties");
        if (url == null) {
            logger.warn("oscar.properties not found on classpath and -Doscar_override_properties not set. "
                    + "Spring will use dev defaults (oscar_mcmaster.properties) — DB connection will likely fail. "
                    + "Fix: add the directory containing oscar.properties to -cp, or pass "
                    + "-Doscar_override_properties=/path/to/oscar.properties");
            return;
        }
        try (InputStream is = url.openStream()) {
            OscarProperties.getInstance().load(is);
        } catch (IOException e) {
            logger.warn("Could not load {}", url, e);
        }
    }

    // Help text stays on stdout: it is the program's interface, not a log record, and the
    // console layout (timestamp + level + class + file:line) would prefix every line of it.
    private static void printUsage() {
        System.out.println("Usage: ImportDemographicDataCli [options]");
        System.out.println();
        System.out.println("Required:");
        System.out.println("  --input <path>        XML file, ZIP file, or directory of patient XML files");
        System.out.println("  --provider <no>       Provider number performing the import");
        System.out.println();
        System.out.println("Optional:");
        System.out.println("  --program <id>        Program ID to associate (default: 0)");
        System.out.println("  --timeshift <days>    Shift dates by N days (default: 0)");
        System.out.println("  --no-match-providers  Disable provider name matching");
        System.out.println("  --help                Show this help and exit");
        System.out.println();
        System.out.println("oscar.properties (with DOCUMENT_DIR and DB config) must be on the classpath.");
    }
}
