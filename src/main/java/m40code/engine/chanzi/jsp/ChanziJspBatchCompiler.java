package m40code.engine.chanzi.jsp;

import org.apache.jasper.JspC;

import java.nio.file.Path;

public class ChanziJspBatchCompiler extends JspC {

    public void compileWebapp(Path webappRoot, Path outputDir) throws org.apache.jasper.JasperException {
        String[] argv = new String[]{
            "-s",
            "-v",
            "-compile",
            "-smap",
            "-dumpsmap",
            "-mapped",
            "-webapp",
            String.valueOf(webappRoot),
            "-d",
            String.valueOf(outputDir),
            "-p",
            "jsp2java"
        };
        this.setArgs(argv);
        this.setCompilerSourceVM("1.8");
        this.setCompilerTargetVM("1.8");
        this.setFailOnError(false);
        this.execute();
    }

    @Override
    public String getCompilerClassName() {
        return "m40code.engine.chanzi.jsp.ChanziJspCompiler";
    }
}
