package m40code.plugin.xml.parser;

import org.w3c.dom.Document;
import m40code.common.rule.M40CodeRule;

/**
 * @author wh1t3p1g
 * @since 2023/5/16
 */
public interface Parser {

    M40CodeRule parse(Document document);
}
