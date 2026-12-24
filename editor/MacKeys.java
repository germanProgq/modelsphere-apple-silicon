import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.*;
import org.modelsphere.jack.actions.AbstractActionsStore;
import org.modelsphere.jack.graphic.MacViewport;
import org.modelsphere.jack.srtool.ApplicationContext;
import org.modelsphere.jack.srtool.DefaultMainFrame;
import org.modelsphere.jack.srtool.graphic.DiagramInternalFrame;
import org.modelsphere.sms.actions.SMSActionsStore;

final class MacKeys {
    private static final int CMD = InputEvent.META_DOWN_MASK;

    private MacKeys() {}

    static void install(DefaultMainFrame frame) {
        bind(frame,KeyEvent.VK_N,CMD,AbstractActionsStore.PROJECT_NEW);
        bind(frame,KeyEvent.VK_O,CMD,AbstractActionsStore.PROJECT_OPEN);
        bind(frame,KeyEvent.VK_S,CMD,AbstractActionsStore.PROJECT_SAVE);
        bind(frame,KeyEvent.VK_S,CMD | InputEvent.SHIFT_DOWN_MASK,AbstractActionsStore.PROJECT_SAVE_AS);
        bind(frame,KeyEvent.VK_Z,CMD,AbstractActionsStore.PROJECT_UNDO);
        bind(frame,KeyEvent.VK_Z,CMD | InputEvent.SHIFT_DOWN_MASK,AbstractActionsStore.PROJECT_REDO);
        bind(frame,KeyEvent.VK_EQUALS,CMD,AbstractActionsStore.ZOOM_IN);
        bind(frame,KeyEvent.VK_EQUALS,CMD | InputEvent.SHIFT_DOWN_MASK,AbstractActionsStore.ZOOM_IN);
        bind(frame,KeyEvent.VK_MINUS,CMD,AbstractActionsStore.ZOOM_OUT);
        frame.getRootPane().registerKeyboardAction(event -> {
            DiagramInternalFrame diagram = frame.getSelectedDiagramInternalFrame();
            if (diagram != null) MacViewport.refit(diagram.getDiagram().getMainView());
        },KeyStroke.getKeyStroke(KeyEvent.VK_0,CMD),JComponent.WHEN_IN_FOCUSED_WINDOW);
        com.apple.eawt.Application app = com.apple.eawt.Application.getApplication();
        app.setAboutHandler(event -> enqueue(frame,SMSActionsStore.APPLICATION_ABOUT));
        app.setPreferencesHandler(event -> enqueue(frame,SMSActionsStore.APPLICATION_PREFERENCES));
    }

    private static void bind(DefaultMainFrame frame,int key,int modifiers,String id) {
        KeyStroke stroke = KeyStroke.getKeyStroke(key,modifiers);
        frame.getRootPane().registerKeyboardAction(event -> perform(frame,id),
                stroke,JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private static void enqueue(DefaultMainFrame frame,String id) {
        SwingUtilities.invokeLater(() -> perform(frame,id));
    }

    private static void perform(DefaultMainFrame frame,String id) {
        Action action = ApplicationContext.getActionStore().getAction(id);
        if (action != null && action.isEnabled())
            action.actionPerformed(new ActionEvent(frame,ActionEvent.ACTION_PERFORMED,id));
    }
}
