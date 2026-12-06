package pk.shop.presentation;

import javafx.scene.Group;
import javafx.scene.shape.SVGPath;
import javax.xml.parsers.DocumentBuilderFactory;

/** Small first-party SVG resources rendered as JavaFX SVGPath nodes. */
public final class Icons {
    private Icons() { }
    public static Group get(String name) {
        try (var stream = Icons.class.getResourceAsStream("/pk/shop/icons/" + name + ".svg")) {
            if (stream == null) throw new IllegalArgumentException("Missing icon: " + name);
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            var document = factory.newDocumentBuilder().parse(stream);
            var paths = document.getElementsByTagName("path");
            Group group = new Group();
            for (int i = 0; i < paths.getLength(); i++) {
                SVGPath path = new SVGPath();
                path.setContent(paths.item(i).getAttributes().getNamedItem("d").getNodeValue());
                path.getStyleClass().add("svg-icon");
                group.getChildren().add(path);
            }
            group.setMouseTransparent(true);
            return group;
        } catch (Exception e) { throw new IllegalStateException("Could not load icon " + name, e); }
    }
}
