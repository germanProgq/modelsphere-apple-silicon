import org.modelsphere.jack.preference.PropertiesManager;
import org.modelsphere.jack.srtool.ApplicationContext;
import org.modelsphere.sms.*;
import org.modelsphere.sms.screen.SMSScreenPerspective;

final class Init {
    private Init() {}

    static void run() throws Exception {
        SMSScreenPerspective.setApplicationNameAndSymbols();
        ApplicationContext.processCommandLineArguments(new String[]{"-nosplash"});
        SMSTerminologyUtil.initInstance();
        SMSTerminologyManager.initInstance();
        PropertiesManager.setVersion(Application.getBuildId());
        PropertiesManager.setPropertiesConverter(new SMSPropertiesConverter());
        PropertiesManager.installDefaultPropertiesSet();
        for (org.modelsphere.sms.Module module : Application.MODULES) module.initModule();
        Application.initMeta();
        ApplicationContext.setSemanticalModel(new SMSSemanticalModel());
    }
}
