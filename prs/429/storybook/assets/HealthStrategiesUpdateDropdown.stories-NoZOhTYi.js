import{n as e}from"./rolldown-runtime-DkW27tQK.js";import{t}from"./react-B6tGW3fj.js";import{t as n}from"./jsx-runtime-ATHzeHXA.js";import{n as r,t as i}from"./HealthStrategiesUpdateDropdown-CM3rYWSn.js";var a;function o(){return(o=e((()=>{a={simple:{strategies:[{name:`strat1`,displayName:`Strategy 1`,description:`This is the first strategy`},{name:`strat2`,displayName:`Strategy 2`,description:`This is the second strategy`},{name:`strat3`,displayName:`Strategy 3`,description:`This is the third strategy`}],defaultAboveCapacity:`strat1`,defaultBelowCapacity:`strat2`},real:{strategies:[{name:`Linear`,displayName:`Linear`,description:`Cow health increases/decreases proportionally to the number of cows over/under the carrying capacity.`},{name:`Constant`,displayName:`Constant`,description:`Cow health changes increases/decreases by the degradation rate, depending on if the number of cows exceeds the carrying capacity.`},{name:`Noop`,displayName:`Do nothing`,description:`Cow health does not change.`}],defaultAboveCapacity:`Linear`,defaultBelowCapacity:`Constant`}}})))()}var s,c,l,u,d,f;function p(){return(p=e((()=>{t(),r(),o(),s=n(),c={title:`components/Game/HealthStrategiesUpdateDropdown`,component:i},l=e=>{let t=t=>({name:t,defaultValue:e.initialValue});return(0,s.jsx)(i,{...e,register:t})},u=l.bind({}),u.args={formName:`belowCapacityStrategy`,displayName:`Below Capacity Strategy`,initialValue:`strat1`,healthUpdateStrategies:a.simple},d=l.bind({}),d.args={formName:`aboveCapacityStrategy`,displayName:`Above Capacity Strategy`,initialValue:`Linear`,healthUpdateStrategies:a.real},f=[`SimpleStrategies`,`RealStrategies`],u.parameters={...u.parameters,docs:{...u.parameters?.docs,source:{originalSource:`args => {
  const register = fieldName => ({
    name: fieldName,
    defaultValue: args.initialValue
  });
  return <HealthStrategiesUpdateDropdown {...args} register={register} />;
}`,...u.parameters?.docs?.source}}},d.parameters={...d.parameters,docs:{...d.parameters?.docs,source:{originalSource:`args => {
  const register = fieldName => ({
    name: fieldName,
    defaultValue: args.initialValue
  });
  return <HealthStrategiesUpdateDropdown {...args} register={register} />;
}`,...d.parameters?.docs?.source}}}})))()}p();export{d as RealStrategies,u as SimpleStrategies,f as __namedExportsOrder,c as default};