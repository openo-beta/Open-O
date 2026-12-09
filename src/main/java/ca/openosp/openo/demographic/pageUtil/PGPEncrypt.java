//CHECKSTYLE:OFF
/**
 * Copyright (c) 2001-2002. Department of Family Medicine, McMaster University. All Rights Reserved.
 * This software is published under the GPL GNU General Public License.
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 * <p>
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * <p>
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA 02111-1307, USA.
 * <p>
 * This software was written for the
 * Department of Family Medicine
 * McMaster University
 * Hamilton
 * Ontario, Canada
 */


package ca.openosp.openo.demographic.pageUtil;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

import ca.openosp.openo.utility.MiscUtils;

import ca.openosp.OscarProperties;
import ca.openosp.openo.util.StringUtils;

/**
 * @author Ronnie Cheng
 */
public class PGPEncrypt {
    // a PGP program that never ends would keep the export page waiting forever
    static final long ENCRYPT_TIMEOUT_MILLIS = TimeUnit.MINUTES.toMillis(60);

    String bin;
    String cmd;
    String key;
    String env;
    long encryptTimeoutMillis = ENCRYPT_TIMEOUT_MILLIS;

    public PGPEncrypt() {
        OscarProperties op = OscarProperties.getInstance();
        this.bin = StringUtils.noNull(op.getProperty("PGP_BIN"));
        if (StringUtils.empty(this.bin))
            MiscUtils.getLogger().debug("Warning: PGP binary executable (PGP_BIN) not set!");
        this.cmd = StringUtils.noNull(op.getProperty("PGP_CMD"));
        if (StringUtils.empty(this.cmd))
            MiscUtils.getLogger().debug("Warning: PGP encryption command (PGP_CMD) not set!");
        this.key = StringUtils.noNull(op.getProperty("PGP_KEY"));
        if (StringUtils.empty(this.key)) MiscUtils.getLogger().debug("Warning: PGP encryption key (PGP_KEY) not set!");
        this.env = StringUtils.noNull(op.getProperty("PGP_ENV"));
        if (StringUtils.empty(this.env))
            MiscUtils.getLogger().debug("Warning: PGP environment variable (PGP_ENV) not set!");
    }

    public boolean check(String dirName) throws Exception {
        if (!Util.checkDir(dirName)) {
            MiscUtils.getLogger().debug("Error! Cannot write to directory [" + dirName + "]");
            return false;
        }
        Runtime rt = Runtime.getRuntime();
        String[] env = {""};
        File dir = new File(dirName);

        boolean rtrn = false;
        try {
            Process proc = rt.exec("touch null.tmp", env, dir);
            int ecode = proc.waitFor();
            if (ecode == 0) {
                String[] cmd = {this.bin, this.cmd, "null.tmp", this.key};
                env[0] = this.env;
                proc = rt.exec(cmd, env, dir);
                BufferedReader stdInput = new BufferedReader(new InputStreamReader(proc.getInputStream()));
                BufferedReader stdError = new BufferedReader(new InputStreamReader(proc.getErrorStream()));

                // read the output from the command
                String s = null;
                while ((s = stdInput.readLine()) != null) {
                    MiscUtils.getLogger().info(s);
                }

                // read any errors from the attempted command
                while ((s = stdError.readLine()) != null) {
                    MiscUtils.getLogger().info(s);
                }

                ecode = proc.waitFor();
                if (ecode == 0) {
                    Util.cleanFile("null.tmp.pgp", dirName);
                    rtrn = true;
                }
                Util.cleanFile("null.tmp", dirName);
            }
        } catch (IOException ex) {
            MiscUtils.getLogger().error("Error", ex);
        }
        return rtrn;
    }

    boolean encrypt(String srcFile, String workDir) throws Exception {
        if (!Util.checkDir(workDir)) {
            MiscUtils.getLogger().debug("Error! Cannot write to directory [" + workDir + "]");
            return false;
        }
        if (StringUtils.empty(srcFile)) {
            MiscUtils.getLogger().debug("Error! Source file not given; nothing to encrypt!");
            return false;
        }
        Runtime rt = Runtime.getRuntime();
        String[] env = {this.env};
        String[] cmd = new String[4];
        cmd[0] = this.bin;
        cmd[1] = this.cmd;
        cmd[2] = srcFile;
        cmd[3] = this.key;
        File dir = new File(workDir);

        try {
            Process proc = rt.exec(cmd, env, dir);
            boolean finished;
            try {
                finished = proc.waitFor(encryptTimeoutMillis, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                // the export stops, so the PGP program is stopped too
                proc.destroyForcibly();
                throw e;
            }
            if (!finished) {
                proc.destroyForcibly();
                MiscUtils.getLogger().error("Error! PGP encryption did not finish within " + TimeUnit.MILLISECONDS.toMinutes(encryptTimeoutMillis) + " minutes, stopped");
                return false;
            }
            if (proc.exitValue() == 0) return true;

        } catch (IOException ex) {
            MiscUtils.getLogger().error("Error", ex);
        }
        return false;
    }
}
