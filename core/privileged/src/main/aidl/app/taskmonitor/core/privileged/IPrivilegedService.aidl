package app.taskmonitor.core.privileged;

import app.taskmonitor.core.metrics.DeviceSample;
import app.taskmonitor.core.metrics.ProcessDetails;
import app.taskmonitor.core.metrics.ProcessId;
import app.taskmonitor.core.metrics.ProcessSnapshot;
import app.taskmonitor.core.privileged.BootReceiver;
import app.taskmonitor.core.privileged.CommandResult;
import app.taskmonitor.core.privileged.ServiceInfo;

/** The door to the root or Shizuku process. */
interface IPrivilegedService {

    ServiceInfo describe() = 1;

    ProcessSnapshot readProcesses() = 2;

    DeviceSample readDevice() = 3;

    /** Apps that have a window, open or among the recent ones. */
    List<String> readOpenPackages() = 4;

    /** Null when the process has ended. */
    @nullable ProcessDetails readDetails(in ProcessId process) = 5;

    /** Returns 0 or the number of the error. A process that has ended already is no error. */
    int sendSignal(in ProcessId process, int signal, boolean withChildren) = 6;

    /** Moves the priority of every thread by the same distance, so that the main thread gets [nice]. Returns 0 or the number of the error. */
    int setPriority(in ProcessId process, int nice) = 7;

    /** Runs a short program of the system to its end. */
    CommandResult run(in String[] command) = 8;

    /** Classes that Android calls after a start, for the apps of one person or profile. None when Android keeps them closed. */
    List<BootReceiver> readBootReceivers(int userId) = 9;

    /** Reserved by Shizuku: the process has to end. */
    void destroy() = 16777114;
}
