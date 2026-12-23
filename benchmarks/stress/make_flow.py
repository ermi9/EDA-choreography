"""Writes a flow of n steps in a row, each on its own service (relay-1 to relay-n).

    python3 make_flow.py 20 > services-20.bpmn
"""
import sys

n = int(sys.argv[1])
name = f"services-{n}"
tasks = "".join(
    f'    <bpmn:serviceTask id="Task_{i}" name="relay {i}" choreo:service="relay-{i}">'
    f'<bpmn:incoming>f{i}</bpmn:incoming><bpmn:outgoing>f{i + 1}</bpmn:outgoing></bpmn:serviceTask>\n'
    for i in range(1, n + 1))
flows = "".join(
    f'    <bpmn:sequenceFlow id="f{i}" sourceRef="{"start" if i == 1 else f"Task_{i - 1}"}" '
    f'targetRef="{"end" if i == n + 1 else f"Task_{i}"}" />\n'
    for i in range(1, n + 2))
shapes = "".join(
    f'      <bpmndi:BPMNShape id="Task_{i}_di" bpmnElement="Task_{i}">'
    f'<dc:Bounds x="{10 + 150 * i}" y="160" width="100" height="80" /></bpmndi:BPMNShape>\n'
    for i in range(1, n + 1))
print(f'''<?xml version="1.0" encoding="UTF-8"?>
<bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL" xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI" xmlns:dc="http://www.omg.org/spec/DD/20100524/DC" xmlns:choreo="http://eda.com/choreography" id="{name}-definitions" targetNamespace="http://eda.com/flows">
  <bpmn:process id="{name}" isExecutable="true">
    <bpmn:documentation>{n} steps in a row, each on its own service that does nothing, for the stress test.</bpmn:documentation>
    <bpmn:startEvent id="start"><bpmn:outgoing>f1</bpmn:outgoing></bpmn:startEvent>
{tasks}    <bpmn:endEvent id="end"><bpmn:incoming>f{n + 1}</bpmn:incoming></bpmn:endEvent>
{flows}  </bpmn:process>
  <bpmndi:BPMNDiagram id="{name}-diagram">
    <bpmndi:BPMNPlane id="{name}-plane" bpmnElement="{name}">
      <bpmndi:BPMNShape id="start_di" bpmnElement="start"><dc:Bounds x="80" y="182" width="36" height="36" /></bpmndi:BPMNShape>
{shapes}      <bpmndi:BPMNShape id="end_di" bpmnElement="end"><dc:Bounds x="{160 + 150 * n}" y="182" width="36" height="36" /></bpmndi:BPMNShape>
    </bpmndi:BPMNPlane>
  </bpmndi:BPMNDiagram>
</bpmn:definitions>''')
