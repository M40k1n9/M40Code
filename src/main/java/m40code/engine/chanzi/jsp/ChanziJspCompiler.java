package m40code.engine.chanzi.jsp;

import org.apache.jasper.compiler.JDTCompiler;

import java.util.Map;

public class ChanziJspCompiler extends JDTCompiler {

    public static final ThreadLocal<String> threadLocalJspFilePath = new ThreadLocal<>();

    @Override
    public boolean isOutDated() {
        return true;
    }

    @Override
    public boolean isOutDated(boolean checkClass) {
        return true;
    }

    @Override
    protected Map<String, org.apache.jasper.compiler.SmapStratum> generateJava() throws Exception {
        String jspFile = this.ctxt.getJspFile();
        String realPath = this.ctxt.getServletContext().getRealPath(jspFile);
        threadLocalJspFilePath.set(realPath);
        return super.generateJava();
    }
}
